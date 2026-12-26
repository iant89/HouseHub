package io.househub.devices;

import io.househub.auth.PasswordHasher;
import io.househub.auth.service.AuthService;
import io.househub.core.security.Caller;
import io.househub.household.HouseholdService;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Per-parent display PINs (ADR-026). Each adult sets their own 4-digit PIN after confirming their own password.
 * A display unlocks with one parent's PIN for 10 minutes. Five wrong PINs for that parent lock that parent's
 * unlocking for 15 minutes, and other parents are not affected. With no PIN set, a display cannot change anything.
 */
@Service
public class PinService {

    public static final Duration UNLOCK_VALIDITY = Duration.ofMinutes(10);
    public static final int MAX_WRONG_PINS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    public static class PasswordIncorrectException extends RuntimeException {
    }

    public static class PinInvalidException extends RuntimeException {
    }

    /** The parent has no PIN, or the member is not a parent in this household. */
    public static class PinNotSetException extends RuntimeException {
    }

    public static class PinLockedException extends RuntimeException {
        private final long retryAfterSeconds;

        public PinLockedException(long retryAfterSeconds) {
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public long getRetryAfterSeconds() {
            return retryAfterSeconds;
        }
    }

    public record Unlock(Instant expiresAt) {
    }

    private final JdbcTemplate jdbc;
    private final HouseholdService households;
    private final AuthService auth;
    private final PasswordHasher hasher;
    private final Clock clock;

    public PinService(JdbcTemplate jdbc, HouseholdService households, AuthService auth, PasswordHasher hasher, Clock clock) {
        this.jdbc = jdbc;
        this.households = households;
        this.auth = auth;
        this.hasher = hasher;
        this.clock = clock;
    }

    /** Sets or changes the caller's own PIN. Ends the caller's unlocks. */
    @Transactional(noRollbackFor = PasswordIncorrectException.class)
    public void setPin(Caller caller, String currentPassword, String newPin) {
        requirePassword(caller, currentPassword);
        UUID household = householdOf(caller);
        Instant now = clock.instant();
        jdbc.update("INSERT INTO parent_pins (account_id, household_id, pin_hash, failed_attempts, locked_until, updated_at)"
                        + " VALUES (?, ?, ?, 0, NULL, ?)"
                        + " ON CONFLICT (account_id) DO UPDATE SET pin_hash = EXCLUDED.pin_hash, failed_attempts = 0,"
                        + " locked_until = NULL, updated_at = EXCLUDED.updated_at",
                caller.accountId(), household, hasher.hash(newPin), Timestamp.from(now));
        endUnlocksOf(caller.accountId());
    }

    /** Removes the caller's own PIN. Ends the caller's unlocks. */
    @Transactional(noRollbackFor = PasswordIncorrectException.class)
    public void removePin(Caller caller, String currentPassword) {
        requirePassword(caller, currentPassword);
        jdbc.update("DELETE FROM parent_pins WHERE account_id = ?", caller.accountId());
        endUnlocksOf(caller.accountId());
    }

    /**
     * A display unlocks with one parent's PIN for 10 minutes. A wrong PIN counts against that parent only.
     * The failure count must survive the refusal, so the exception does not roll back.
     */
    @Transactional(noRollbackFor = PinInvalidException.class)
    public Unlock unlock(DeviceService.DevicePrincipal device, UUID memberId, String pin) {
        UUID accountId = auth.accountIdForMember(memberId)
                .filter(id -> households.householdOfMember(memberId).filter(device.householdId()::equals).isPresent())
                .orElseThrow(PinNotSetException::new);
        Instant now = clock.instant();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT pin_hash, failed_attempts, locked_until FROM parent_pins WHERE account_id = ? FOR UPDATE",
                accountId);
        if (rows.isEmpty()) {
            throw new PinNotSetException();
        }
        Map<String, Object> row = rows.get(0);
        Timestamp lockedUntil = (Timestamp) row.get("locked_until");
        if (lockedUntil != null && lockedUntil.toInstant().isAfter(now)) {
            throw new PinLockedException(Math.max(1, Duration.between(now, lockedUntil.toInstant()).toSeconds()));
        }
        if (!hasher.matches(pin, (String) row.get("pin_hash"))) {
            int failures = ((Number) row.get("failed_attempts")).intValue() + 1;
            if (failures >= MAX_WRONG_PINS) {
                jdbc.update("UPDATE parent_pins SET failed_attempts = 0, locked_until = ? WHERE account_id = ?",
                        Timestamp.from(now.plus(LOCK_DURATION)), accountId);
            } else {
                jdbc.update("UPDATE parent_pins SET failed_attempts = ? WHERE account_id = ?", failures, accountId);
            }
            throw new PinInvalidException();
        }
        jdbc.update("UPDATE parent_pins SET failed_attempts = 0, locked_until = NULL WHERE account_id = ?", accountId);
        Instant expires = now.plus(UNLOCK_VALIDITY);
        jdbc.update("DELETE FROM pin_unlocks WHERE device_id = ? AND expires_at <= ?", device.deviceId(), Timestamp.from(now));
        jdbc.update("INSERT INTO pin_unlocks (device_id, account_id, expires_at, created_at) VALUES (?, ?, ?, ?)",
                device.deviceId(), accountId, Timestamp.from(expires), Timestamp.from(now));
        return new Unlock(expires);
    }

    /**
     * Tasks from a display: only with an unexpired parent unlock. With no PIN set there is no unlock, so a display
     * cannot change tasks at all. Checking off a chore never calls this (ADR-017).
     */
    @Transactional(readOnly = true)
    public boolean mayEditTasks(DeviceService.DevicePrincipal device) {
        return hasUnlock(device.deviceId());
    }

    /**
     * Events and members from a display: always needs an unexpired parent unlock (API.md section 6). The gate proves
     * that a parent unlocked the display, not who is standing at it (O-32).
     */
    @Transactional(readOnly = true)
    public boolean mayEditEventsAndMembers(DeviceService.DevicePrincipal device) {
        return hasUnlock(device.deviceId());
    }

    /** Ends the display's parent unlock at once, for a switch to child mode or the display going inactive. */
    @Transactional
    public void endUnlock(DeviceService.DevicePrincipal device) {
        jdbc.update("DELETE FROM pin_unlocks WHERE device_id = ?", device.deviceId());
    }

    /**
     * True when the display has an unexpired unlock by a parent who is still enabled and active. An unlock whose
     * parent was disabled, deactivated or removed stops counting at once, and its row is deleted here.
     */
    private boolean hasUnlock(UUID deviceId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, account_id FROM pin_unlocks WHERE device_id = ? AND expires_at > ?",
                deviceId, Timestamp.from(clock.instant()));
        boolean live = false;
        for (Map<String, Object> row : rows) {
            if (auth.isActiveParent((UUID) row.get("account_id"))) {
                live = true;
            } else {
                jdbc.update("DELETE FROM pin_unlocks WHERE id = ?", row.get("id"));
            }
        }
        return live;
    }

    private void requirePassword(Caller caller, String currentPassword) {
        if (currentPassword == null || !auth.confirmPassword(caller.accountId(), currentPassword)) {
            throw new PasswordIncorrectException();
        }
    }

    private UUID householdOf(Caller caller) {
        return households.householdOfMember(caller.memberId())
                .orElseThrow(() -> new IllegalStateException("Caller's member is missing"));
    }

    private void endUnlocksOf(UUID accountId) {
        jdbc.update("DELETE FROM pin_unlocks WHERE account_id = ?", accountId);
    }
}
