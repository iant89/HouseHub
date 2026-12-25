package io.househub.auth.setup;

import io.househub.auth.service.SessionTokens;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * One-time code for creating the first admin (coordinator decision, 2026-12-25; owner may change).
 * The code is printed in the server log when no admin exists, expires after 60 minutes, and is
 * discarded after 5 wrong attempts or on success. It is kept only as a hash in memory, so a restart
 * issues a new code if setup is still open.
 */
@Component
public class SetupCodeService {

    private static final Logger log = LoggerFactory.getLogger(SetupCodeService.class);
    private static final Duration VALIDITY = Duration.ofMinutes(60);
    private static final int MAX_ATTEMPTS = 5;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no 0/O or 1/I
    private static final SecureRandom RANDOM = new SecureRandom();

    private final Clock clock;
    private byte[] codeHash;
    private Instant expiresAt;
    private int attempts;

    public SetupCodeService(Clock clock) {
        this.clock = clock;
    }

    /** Creates a new code, logs it, and returns it (the return value is for tests and the start-up hook only). */
    public synchronized String open() {
        String code = newCode();
        codeHash = hash(code);
        expiresAt = clock.instant().plus(VALIDITY);
        attempts = 0;
        log.warn("First-admin setup code: {}  (valid 60 minutes, one use; open POST /api/v1/setup/admin)", code);
        return code;
    }

    /** True if the code matches and is still valid. A wrong attempt counts, and the code is discarded after the limit. */
    public synchronized boolean verify(String submitted) {
        if (codeHash == null || clock.instant().isAfter(expiresAt)) {
            return false;
        }
        boolean ok = submitted != null && MessageDigest.isEqual(hash(normalise(submitted)), codeHash);
        if (ok) {
            close(); // a correct code is consumed, so it works once
        } else {
            attempts++;
            if (attempts >= MAX_ATTEMPTS) {
                close();
                log.warn("First-admin setup was closed after {} wrong codes. Restart the server to get a new code.", MAX_ATTEMPTS);
            }
        }
        return ok;
    }

    public synchronized boolean isOpen() {
        return codeHash != null && clock.instant().isBefore(expiresAt);
    }

    public synchronized void close() {
        codeHash = null;
        expiresAt = null;
        attempts = 0;
    }

    private static String newCode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            if (i == 5) sb.append('-');
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }

    private static String normalise(String code) {
        return code.trim().toUpperCase().replace("-", "");
    }

    private static byte[] hash(String value) {
        // The code is short and one-time, so a fast hash is enough here; it never leaves memory.
        String canonical = value.contains("-") ? normalise(value) : value;
        return SessionTokens.hash("setup:" + canonical);
    }
}
