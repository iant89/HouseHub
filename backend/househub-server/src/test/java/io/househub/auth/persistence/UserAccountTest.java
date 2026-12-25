package io.househub.auth.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserAccountTest {

    private static final Instant NOW = Instant.parse("2026-12-25T07:00:00Z");

    private UserAccount account() {
        return new UserAccount(UUID.randomUUID(), UUID.randomUUID(), "ian", "hash", true);
    }

    @Test
    void locksAfterTheMaximumNumberOfFailures() {
        UserAccount account = account();
        for (int i = 0; i < 4; i++) {
            account.recordFailure(NOW, 5, 15);
        }
        assertThat(account.isLockedAt(NOW)).isFalse();

        account.recordFailure(NOW, 5, 15);
        assertThat(account.isLockedAt(NOW)).isTrue();
        assertThat(account.getLockedUntil()).isEqualTo(NOW.plusSeconds(15 * 60));
        assertThat(account.getFailedLogins()).isZero();
    }

    @Test
    void lockEndsAtTheLockoutTime() {
        UserAccount account = account();
        for (int i = 0; i < 5; i++) {
            account.recordFailure(NOW, 5, 15);
        }
        assertThat(account.isLockedAt(NOW.plusSeconds(15 * 60))).isFalse();
    }

    @Test
    void successClearsFailuresAndLock() {
        UserAccount account = account();
        account.recordFailure(NOW, 2, 15);
        account.recordFailure(NOW, 2, 15);
        assertThat(account.isLockedAt(NOW)).isTrue();

        account.recordSuccess(NOW);
        assertThat(account.isLockedAt(NOW)).isFalse();
        assertThat(account.getFailedLogins()).isZero();
        assertThat(account.getLastLoginAt()).isEqualTo(NOW);
    }
}
