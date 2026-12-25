package io.househub.devices;

import io.househub.auth.service.SessionTokens;
import io.househub.core.security.Caller;
import io.househub.auth.service.AuthService;
import io.househub.household.HouseholdService;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Wall display and browser devices (API.md section 3.2). Only the admin provisions devices (O-1).
 * A pairing code is single use and expires after {@link #PAIRING_VALIDITY} (O-24 recommendation,
 * owner to confirm). The device token is issued once, at pairing, and stored as a hash.
 */
@Service
public class DeviceService {

    public static final Duration PAIRING_VALIDITY = Duration.ofMinutes(10);
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O or 1/I
    private static final SecureRandom RANDOM = new SecureRandom();

    public record PairingCode(String code, Instant expiresAt) {
    }

    public record PairedDevice(UUID deviceId, String token) {
    }

    public record DeviceView(UUID id, String name, String kind, Instant lastSeenAt, boolean revoked) {
    }

    /** The device behind a valid bearer token. */
    public record DevicePrincipal(UUID deviceId, UUID householdId, String kind) {
    }

    private final JdbcTemplate jdbc;
    private final HouseholdService households;
    private final AuthService auth;
    private final Clock clock;

    public DeviceService(JdbcTemplate jdbc, HouseholdService households, AuthService auth, Clock clock) {
        this.auth = auth;
        this.jdbc = jdbc;
        this.households = households;
        this.clock = clock;
    }

    @Transactional
    public PairingCode createPairingCode(Caller admin, String deviceName, String deviceKind) {
        requireAdmin(admin);
        UUID household = households.householdOfMember(admin.memberId())
                .orElseThrow(() -> new IllegalStateException("Caller's member is missing"));
        String code = newCode();
        Instant now = clock.instant();
        Instant expires = now.plus(PAIRING_VALIDITY);
        jdbc.update("INSERT INTO device_pairing_codes (id, household_id, code_hash, device_name, device_kind, created_by_account_id, created_at, expires_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                UUID.randomUUID(), household, SessionTokens.hash("pair:" + normalise(code)), deviceName.trim(), deviceKind,
                admin.accountId(), java.sql.Timestamp.from(now), java.sql.Timestamp.from(expires));
        return new PairingCode(code, expires);
    }

    /** Exchanges a pairing code for a device token. The code is used once; a wrong or expired code is refused. */
    @Transactional
    public PairedDevice exchange(String code) {
        Instant now = clock.instant();
        List<java.util.Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, household_id, device_name, device_kind, created_by_account_id FROM device_pairing_codes"
                        + " WHERE code_hash = ? AND used_at IS NULL AND expires_at > ? FOR UPDATE",
                SessionTokens.hash("pair:" + normalise(code)), java.sql.Timestamp.from(now));
        if (rows.isEmpty()) {
            throw new PairingCodeInvalidException();
        }
        var row = rows.get(0);
        // The code dies with the admin who issued it: deactivated, disabled or demoted accounts cannot pair.
        if (!auth.isActiveAdmin((UUID) row.get("created_by_account_id"))) {
            throw new PairingCodeInvalidException();
        }
        UUID pairingId = (UUID) row.get("id");
        UUID household = (UUID) row.get("household_id");
        String token = SessionTokens.newToken();
        UUID deviceId = UUID.randomUUID();
        jdbc.update("INSERT INTO devices (id, household_id, name, kind, token_hash, created_at, updated_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?)",
                deviceId, household, row.get("device_name"), row.get("device_kind"), SessionTokens.hash(token),
                java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        jdbc.update("UPDATE device_pairing_codes SET used_at = ?, device_id = ? WHERE id = ?",
                java.sql.Timestamp.from(now), deviceId, pairingId);
        return new PairedDevice(deviceId, token);
    }

    @Transactional(readOnly = true)
    public List<DeviceView> list(Caller caller) {
        requireAdmin(caller);
        UUID household = households.householdOfMember(caller.memberId())
                .orElseThrow(() -> new IllegalStateException("Caller's member is missing"));
        return jdbc.query("SELECT id, name, kind, last_seen_at, revoked_at FROM devices WHERE household_id = ? ORDER BY created_at, id",
                (rs, n) -> new DeviceView(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("kind"),
                        rs.getTimestamp("last_seen_at") == null ? null : rs.getTimestamp("last_seen_at").toInstant(),
                        rs.getTimestamp("revoked_at") != null),
                household);
    }

    @Transactional
    public void revoke(Caller admin, UUID deviceId) {
        requireAdmin(admin);
        UUID household = households.householdOfMember(admin.memberId())
                .orElseThrow(() -> new IllegalStateException("Caller's member is missing"));
        int changed = jdbc.update("UPDATE devices SET revoked_at = ?, updated_at = ? WHERE id = ? AND household_id = ? AND revoked_at IS NULL",
                java.sql.Timestamp.from(clock.instant()), java.sql.Timestamp.from(clock.instant()), deviceId, household);
        if (changed == 0) {
            throw new DeviceNotFoundException();
        }
    }

    /** Resolves a bearer token to an active device, or empty. */
    @Transactional
    public Optional<DevicePrincipal> resolveToken(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        List<java.util.Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, household_id, kind FROM devices WHERE token_hash = ? AND revoked_at IS NULL",
                SessionTokens.hash(token));
        if (rows.isEmpty()) return Optional.empty();
        var row = rows.get(0);
        UUID id = (UUID) row.get("id");
        jdbc.update("UPDATE devices SET last_seen_at = ? WHERE id = ?", java.sql.Timestamp.from(clock.instant()), id);
        return Optional.of(new DevicePrincipal(id, (UUID) row.get("household_id"), (String) row.get("kind")));
    }

    static void requireAdmin(Caller caller) {
        if (caller == null || !caller.admin()) {
            throw new AdminRequiredException();
        }
    }

    static String newCode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            if (i == 4) sb.append('-');
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    static String normalise(String code) {
        return code.trim().toUpperCase(java.util.Locale.ROOT).replace("-", "");
    }
}
