package io.househub.devices;

import io.househub.auth.PasswordHasher;
import io.househub.auth.service.AuthService;
import io.househub.core.security.Caller;
import io.househub.household.HouseholdService;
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
 * Household display PIN (ADR-017, O-7, O-1). Any adult sets or removes it, after confirming their current password.
 * A display unlocks with the PIN for 10 minutes; five wrong PINs lock unlocking for 15 minutes.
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

    @Transactional(noRollbackFor = PasswordIncorrectException.class)
    public void setPin(Caller caller, String currentPassword, String newPin) {
        requirePassword(caller, currentPassword);
        UUID household = householdOf(caller);
        Instant now = clock.instant();
        jdbc.update("INSERT INTO display_pin (household_id, pin_hash, failed_attempts, locked_until, set_by_account_id, updated_at)"
                        + " VALUES (?, ?, 0, NULL, ?, ?)"
                        + " ON CONFLICT (household_id) DO UPDATE SET pin_hash = EXCLUDED.pin_hash, failed_attempts = 0,"
                        + " locked_until = NULL, set_by_account_id = EXCLUDED.set_by_account_id, updated_at = EXCLUDED.updated_at",
                household, hasher.hash(newPin), caller.accountId(), java.sql.Timestamp.from(now));
        expireUnlocks(household);
    }

    @Transactional(noRollbackFor = PasswordIncorrectException.class)
    public void removePin(Caller caller, String currentPassword) {
        requirePassword(caller, currentPassword);
        UUID household = householdOf(caller);
        jdbc.update("DELETE FROM display_pin WHERE household_id = ?", household);
        expireUnlocks(household);
    }

    /**
     * Checks the PIN for a display and records a 10-minute unlock. A wrong PIN counts towards a 15-minute lock.
     * The failure count must survive the refusal, so the exception does not roll back.
     */
    @Transactional(noRollbackFor = PinInvalidException.class)
    public Unlock unlock(DeviceService.DevicePrincipal device, String pin) {
        Instant now = clock.instant();
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT pin_hash, failed_attempts, locked_until FROM display_pin WHERE household_id = ? FOR UPDATE",
                device.householdId());
        if (rows.isEmpty()) {
            throw new PinNotSetException();
        }
        Map<String, Object> row = rows.get(0);
        java.sql.Timestamp lockedUntil = (java.sql.Timestamp) row.get("locked_until");
        if (lockedUntil != null && lockedUntil.toInstant().isAfter(now)) {
            throw new PinLockedException(Math.max(1, Duration.between(now, lockedUntil.toInstant()).toSeconds()));
        }
        if (!hasher.matches(pin, (String) row.get("pin_hash"))) {
            int failures = ((Number) row.get("failed_attempts")).intValue() + 1;
            if (failures >= MAX_WRONG_PINS) {
                jdbc.update("UPDATE display_pin SET failed_attempts = 0, locked_until = ? WHERE household_id = ?",
                        java.sql.Timestamp.from(now.plus(LOCK_DURATION)), device.householdId());
            } else {
                jdbc.update("UPDATE display_pin SET failed_attempts = ? WHERE household_id = ?", failures, device.householdId());
            }
            throw new PinInvalidException();
        }
        jdbc.update("UPDATE display_pin SET failed_attempts = 0, locked_until = NULL WHERE household_id = ?", device.householdId());
        Instant expires = now.plus(UNLOCK_VALIDITY);
        jdbc.update("DELETE FROM pin_unlocks WHERE device_id = ? AND expires_at <= ?",
                device.deviceId(), java.sql.Timestamp.from(now));
        jdbc.update("INSERT INTO pin_unlocks (device_id, expires_at, created_at) VALUES (?, ?, ?)",
                device.deviceId(), java.sql.Timestamp.from(expires), java.sql.Timestamp.from(now));
        return new Unlock(expires);
    }

    /**
     * Tasks from a display: only with an unexpired parent unlock. With no PIN set there is no unlock, so a display
     * cannot change tasks at all (owner principle, defaulted by the coordinator 2026-12-26). Checking off a chore
     * never calls this (ADR-017).
     */
    @Transactional(readOnly = true)
    public boolean mayEditTasks(DeviceService.DevicePrincipal device) {
        return hasUnlock(device.deviceId());
    }

    /** Ends the display's parent unlock at once, for a switch to child mode or the display going inactive. */
    @Transactional
    public void endUnlock(DeviceService.DevicePrincipal device) {
        jdbc.update("DELETE FROM pin_unlocks WHERE device_id = ?", device.deviceId());
    }

    /**
     * Events and members from a display: always needs an unexpired unlock (API.md section 6). Whether this holds
     * when no PIN is set is an owner question, so this is strict until it is answered.
     * The gate proves an unlock, not that a parent is at the display (O-32): callers must not treat it as a parent check.
     */
    @Transactional(readOnly = true)
    public boolean mayEditEventsAndMembers(DeviceService.DevicePrincipal device) {
        return hasUnlock(device.deviceId());
    }

    private boolean hasUnlock(UUID deviceId) {
        Integer unlocked = jdbc.queryForObject(
                "SELECT count(*) FROM pin_unlocks WHERE device_id = ? AND expires_at > ?", Integer.class,
                deviceId, java.sql.Timestamp.from(clock.instant()));
        return unlocked != null && unlocked > 0;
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

    private void expireUnlocks(UUID household) {
        jdbc.update("DELETE FROM pin_unlocks WHERE device_id IN (SELECT id FROM devices WHERE household_id = ?)", household);
    }
}
