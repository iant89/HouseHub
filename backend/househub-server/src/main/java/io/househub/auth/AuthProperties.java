package io.househub.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Sign-in settings. The values are the recommendations in DECISIONS.md O-7, which the owner has
 * not yet confirmed. They are configuration, so the owner can change them without a code change.
 */
@ConfigurationProperties(prefix = "househub.auth")
public record AuthProperties(
        int sessionIdleDays,
        int sessionMaxDays,
        int maxFailedLogins,
        int lockoutMinutes,
        boolean cookieSecure) {

    public AuthProperties {
        if (sessionIdleDays < 1) throw new IllegalArgumentException("sessionIdleDays must be at least 1");
        if (sessionMaxDays < sessionIdleDays) throw new IllegalArgumentException("sessionMaxDays must be at least sessionIdleDays");
        if (maxFailedLogins < 1) throw new IllegalArgumentException("maxFailedLogins must be at least 1");
        if (lockoutMinutes < 1) throw new IllegalArgumentException("lockoutMinutes must be at least 1");
    }

    public static AuthProperties defaults() {
        return new AuthProperties(14, 90, 5, 15, false);
    }
}
