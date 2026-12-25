package io.househub.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.househub.auth.AuthProperties;
import io.househub.auth.PasswordHasher;
import io.househub.auth.error.AccountLockedException;
import io.househub.auth.error.InvalidCredentialsException;
import io.househub.auth.persistence.AuthSessionRepository;
import io.househub.auth.persistence.UserAccount;
import io.househub.auth.persistence.UserAccountRepository;
import io.househub.household.HouseholdService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-25T07:00:00Z");

    private UserAccountRepository accounts;
    private AuthSessionRepository sessions;
    private PasswordHasher hasher;
    private AuthService service;
    private UserAccount ian;
    private HouseholdService households;

    @BeforeEach
    void setUp() {
        accounts = mock(UserAccountRepository.class);
        sessions = mock(AuthSessionRepository.class);
        hasher = new PasswordHasher();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        households = mock(HouseholdService.class);
        when(households.isMemberActive(any())).thenReturn(true);
        service = new AuthService(accounts, sessions, hasher, AuthProperties.defaults(), clock, households);
        ian = new UserAccount(UUID.randomUUID(), UUID.randomUUID(), "ian", hasher.hash("correct horse"), true);
        when(accounts.findForSignInByUsername("ian")).thenReturn(Optional.of(ian));
    }

    @Test
    void successfulLoginReturnsATokenAndStartsASession() {
        AuthService.LoginResult result = service.login("ian", "correct horse", "test-agent");

        assertThat(result.token()).isNotBlank();
        assertThat(result.accountId()).isEqualTo(ian.getId());
        assertThat(result.admin()).isTrue();
        assertThat(result.expiresAt()).isEqualTo(NOW.plusSeconds(14L * 24 * 60 * 60));
        verify(sessions).save(any());
    }

    @Test
    void wrongPasswordIsRejectedAndCounted() {
        assertThatThrownBy(() -> service.login("ian", "wrong", null))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThat(ian.getFailedLogins()).isEqualTo(1);
        verify(sessions, never()).save(any());
    }

    @Test
    void unknownUserGetsTheSameErrorAsAWrongPassword() {
        when(accounts.findForSignInByUsername(anyString())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.login("nobody", "whatever", null))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void lockedAccountIsRefusedEvenWithTheRightPassword() {
        for (int i = 0; i < 5; i++) {
            ian.recordFailure(NOW, 5, 15);
        }
        assertThatThrownBy(() -> service.login("ian", "correct horse", null))
                .isInstanceOf(AccountLockedException.class)
                .satisfies(e -> assertThat(((AccountLockedException) e).getRetryAfterSeconds()).isEqualTo(900));
        verify(sessions, never()).save(any());
    }

    @Test
    void inactiveMemberCannotSignIn() {
        when(households.isMemberActive(any())).thenReturn(false);
        assertThatThrownBy(() -> service.login("ian", "correct horse", null))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(sessions, never()).save(any());
    }

    @Test
    void currentAccountIsEmptyForAnUnknownToken() {
        when(sessions.findByTokenHash(any())).thenReturn(Optional.empty());
        assertThat(service.currentAccount("not-a-token")).isEmpty();
        assertThat(service.currentAccount(null)).isEmpty();
    }
}
