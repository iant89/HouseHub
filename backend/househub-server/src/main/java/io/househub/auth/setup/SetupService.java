package io.househub.auth.setup;

import io.househub.auth.PasswordHasher;
import io.househub.auth.error.SetupClosedException;
import io.househub.auth.error.SetupCodeInvalidException;
import io.househub.auth.error.SetupInvalidException;
import io.househub.auth.persistence.UserAccountRepository;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the household, its first adult member and the admin account in one transaction.
 * The setup code is consumed before the insert. If the insert fails, the code stays used and a
 * restart issues a new one.
 */
@Service
public class SetupService {

    public record Created(UUID accountId, UUID memberId) {
    }

    private final UserAccountRepository accounts;
    private final SetupCodeService codes;
    private final PasswordHasher hasher;
    private final JdbcTemplate jdbc;

    public SetupService(UserAccountRepository accounts, SetupCodeService codes, PasswordHasher hasher, JdbcTemplate jdbc) {
        this.accounts = accounts;
        this.codes = codes;
        this.hasher = hasher;
        this.jdbc = jdbc;
    }

    /** Opens setup on start-up if no admin exists yet. */
    @EventListener(ApplicationReadyEvent.class)
    public void openIfNoAdmin() {
        if (!accounts.existsByAdminTrue()) {
            codes.open();
        }
    }

    @Transactional
    public Created createFirstAdmin(SetupController.AdminSetupRequest request) {
        if (accounts.existsByAdminTrue()) {
            throw new SetupClosedException();
        }
        // Validate the input before the code is used, so a typo does not close setup.
        if (!ZoneId.getAvailableZoneIds().contains(request.timeZone())) {
            throw new SetupInvalidException("timeZone must be an IANA zone such as Europe/London");
        }
        if (!codes.verify(request.setupCode())) {
            throw new SetupCodeInvalidException();
        }
        UUID household = UUID.randomUUID();
        UUID member = UUID.randomUUID();
        UUID account = UUID.randomUUID();
        jdbc.update("INSERT INTO households (id, name, time_zone) VALUES (?, ?, ?)",
                household, request.householdName(), request.timeZone());
        jdbc.update("INSERT INTO family_members (id, household_id, display_name, kind, colour) VALUES (?, ?, ?, 'ADULT', '#2f6fd6')",
                member, household, request.displayName());
        jdbc.update("INSERT INTO user_accounts (id, member_id, username, password_hash, is_admin) VALUES (?, ?, ?, ?, true)",
                account, member, request.username(), hasher.hash(request.password()));
        codes.close();
        return new Created(account, member);
    }
}
