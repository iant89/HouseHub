package io.househub.core.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Fixed-window limiter, in memory, keyed by client address (API.md section 2, O-7 rate limits).
 * Forwarded headers are not read, so the key is the TCP peer address. Behind a reverse proxy every
 * client then shares one key until a trusted-proxy setting exists (ADR-023).
 */
@Component
public class RateLimiter {

    /** Attempts allowed per key in one window. */
    public static final int LIMIT = 20;
    public static final Duration WINDOW = Duration.ofMinutes(10);

    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Result: empty if allowed, or the seconds to wait if the key is over the limit. */
    public long retryAfterSeconds(String key) {
        Instant now = clock.instant();
        Window w = windows.compute(key, (k, old) ->
                old == null || !now.isBefore(old.start.plus(WINDOW)) ? new Window(now) : old);
        if (w.count.incrementAndGet() <= LIMIT) {
            return 0;
        }
        return Math.max(1, Duration.between(now, w.start.plus(WINDOW)).toSeconds());
    }

    private static final class Window {
        final Instant start;
        final java.util.concurrent.atomic.AtomicInteger count = new java.util.concurrent.atomic.AtomicInteger();

        Window(Instant start) {
            this.start = start;
        }
    }
}
