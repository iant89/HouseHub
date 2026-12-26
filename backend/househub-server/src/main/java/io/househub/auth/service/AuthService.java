package io.househub.auth.service;

import io.househub.auth.AuthProperties;
import io.househub.auth.PasswordHasher;
import io.househub.auth.error.AccountLockedException;
import io.househub.auth.error.InvalidCredentialsException;
import io.househub.auth.persistence.AuthSession;
import io.househub.auth.persistence.AuthSessionRepository;
import io.househub.auth.persistence.UserAccount;
import io.househub.auth.persistence.UserAccountRepository;
import io.househub.household.HouseholdService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sign-in, sign-out and session lookup for adult accounts (API.md section 2, DATABASE.md section 3.2).
 * Children have no account, so they never reach this service.
 */
@Service
public class AuthService {

    /** A sign-in result. The token is returned once and is never stored. */
    public record LoginResult(String token, UUID accountId, boolean admin, Instant expiresAt) {
    }

    /** The account behind a valid session. */
    public record CurrentAccount(UUID accountId, UUID memberId, String username, boolean admin) {
    }

    private final UserAccountRepository accounts;
    private final AuthSessionRepository sessions;
    private final PasswordHasher hasher;
    private final AuthProperties properties;
    private final Clock clock;
    private final HouseholdService households;
    private final String dummyHash;

    public AuthService(UserAccountRepository accounts, AuthSessionRepository sessions,
                       PasswordHasher hasher, AuthProperties properties, Clock clock,
                       HouseholdService households) {
        this.households = households;
        this.accounts = accounts;
        this.sessions = sessions;
        this.hasher = hasher;
        this.properties = properties;
        this.clock = clock;
        // Checked against when no account matches, so an unknown username takes about as long as a wrong password.
        this.dummyHash = hasher.hash("not-a-real-password");
    }

    /** Failed attempts must be saved, so an error from this method does not roll the transaction back. */
    @Transactional(noRollbackFor = InvalidCredentialsException.class)
    public LoginResult login(String username, String rawPassword, String userAgent) {
        Instant now = clock.instant();
        Optional<UserAccount> found = accounts.findForSignInByUsername(username);
        if (found.isEmpty()) {
            hasher.matches(rawPassword, dummyHash);
            throw new InvalidCredentialsException();
        }
        UserAccount account = found.get();
        if (account.isLockedAt(now)) {
            long seconds = Duration.between(now, account.getLockedUntil()).toSeconds();
            throw new AccountLockedException(Math.max(1, seconds));
        }
        // Always hash, so a disabled account takes the same time as a wrong password.
        boolean passwordMatches = hasher.matches(rawPassword, account.getPasswordHash());
        if (!account.isEnabled() || !passwordMatches || !isMemberActive(account)) {
            account.recordFailure(now, properties.maxFailedLogins(), properties.lockoutMinutes());
            accounts.saveAndFlush(account);
            throw new InvalidCredentialsException();
        }
        account.recordSuccess(now);
        accounts.saveAndFlush(account);

        String token = SessionTokens.newToken();
        Instant expiresAt = sessionExpiry(now, now);
        sessions.save(new AuthSession(UUID.randomUUID(), account.getId(), SessionTokens.hash(token), now,
                expiresAt, truncate(userAgent)));
        return new LoginResult(token, account.getId(), account.isAdmin(), expiresAt);
    }

    /**
     * Confirms the account's password before a sensitive change. A wrong password counts towards the same lock as
     * sign-in, and a locked account is refused. Failures are saved, so the caller must not roll back on a false result.
     */
    @Transactional(noRollbackFor = AccountLockedException.class)
    public boolean confirmPassword(UUID accountId, String rawPassword) {
        Instant now = clock.instant();
        Optional<UserAccount> found = accounts.findForUpdateById(accountId);
        if (found.isEmpty()) {
            return false;
        }
        UserAccount account = found.get();
        if (account.isLockedAt(now)) {
            long seconds = Duration.between(now, account.getLockedUntil()).toSeconds();
            throw new AccountLockedException(Math.max(1, seconds));
        }
        boolean matches = account.isEnabled() && hasher.matches(rawPassword, account.getPasswordHash());
        if (!matches) {
            account.recordFailure(now, properties.maxFailedLogins(), properties.lockoutMinutes());
            accounts.saveAndFlush(account);
        }
        return matches;
    }

    /** True when the account is enabled, is an admin, and its member is still active. Used by other modules. */
    @Transactional(readOnly = true)
    public boolean isActiveAdmin(UUID accountId) {
        return accounts.findById(accountId)
                .filter(acc -> acc.isEnabled() && acc.isAdmin())
                .map(acc -> households.isMemberActive(acc.getMemberId()))
                .orElse(false);
    }

    /** True when the account is enabled and its member is still active. An open unlock is ignored once this is false. */
    @Transactional(readOnly = true)
    public boolean isActiveParent(UUID accountId) {
        return accounts.findById(accountId)
                .filter(acc -> acc.isEnabled())
                .map(this::isMemberActive)
                .orElse(false);
    }

    /** The account id for a member who has a login, or empty. Used by the display PIN to find a parent's PIN. */
    @Transactional(readOnly = true)
    public Optional<UUID> accountIdForMember(UUID memberId) {
        return accounts.findByMemberId(memberId)
                .filter(acc -> acc.isEnabled() && isMemberActive(acc))
                .map(UserAccount::getId);
    }

    /** Returns the account for an active session and slides its idle expiry, or empty if none is valid. */
    @Transactional
    public Optional<CurrentAccount> currentAccount(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        Optional<AuthSession> found = sessions.findByTokenHash(SessionTokens.hash(token));
        if (found.isEmpty() || !found.get().isActiveAt(now)) {
            return Optional.empty();
        }
        AuthSession session = found.get();
        UserAccount account = accounts.findById(session.getAccountId()).orElse(null);
        if (account == null || !account.isEnabled() || !isMemberActive(account)) {
            return Optional.empty();
        }
        session.touch(now, now.plus(Duration.ofDays(properties.sessionIdleDays())),
                session.getCreatedAt().plus(Duration.ofDays(properties.sessionMaxDays())));
        return Optional.of(new CurrentAccount(account.getId(), account.getMemberId(), account.getUsername(),
                account.isAdmin()));
    }

    @Transactional
    public void logout(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        sessions.findByTokenHash(SessionTokens.hash(token)).ifPresent(s -> s.revoke(clock.instant()));
    }

    private boolean isMemberActive(UserAccount account) {
        // An inactive member keeps no sign-in (coordinator default, owner to confirm).
        return households.isMemberActive(account.getMemberId());
    }

    private Instant sessionExpiry(Instant createdAt, Instant now) {
        Instant idle = now.plus(Duration.ofDays(properties.sessionIdleDays()));
        Instant absolute = createdAt.plus(Duration.ofDays(properties.sessionMaxDays()));
        return idle.isAfter(absolute) ? absolute : idle;
    }

    private static String truncate(String userAgent) {
        if (userAgent == null) return null;
        return userAgent.length() <= 255 ? userAgent : userAgent.substring(0, 255);
    }
}
