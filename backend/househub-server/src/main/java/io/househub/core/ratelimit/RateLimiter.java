package io.househub.core.ratelimit;

import java.net.InetAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * Fixed-window limiter, in memory (ADR-023). The key is the TCP peer address, never a forwarded header.
 * IPv6 clients are keyed by their /64, because one device can use a whole /64. Expired windows are
 * removed once the map grows past a bound, so memory stays limited.
 */
@Component
public class RateLimiter {

    /** Attempts allowed per key in one window. */
    public static final int LIMIT = 20;
    public static final Duration WINDOW = Duration.ofMinutes(10);
    static final int PRUNE_ABOVE = 10_000;

    private final Clock clock;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** Returns 0 if the attempt is allowed, or the whole seconds to wait (rounded up) if it is refused. */
    public long retryAfterSeconds(String remoteAddress) {
        return retryAfterSeconds("", remoteAddress);
    }

    /** As {@link #retryAfterSeconds(String)}, but counted in a separate bucket per purpose (for example "pair"). */
    public long retryAfterSeconds(String bucket, String remoteAddress) {
        Instant now = clock.instant();
        if (windows.size() > PRUNE_ABOVE) {
            prune(now);
        }
        Window w = windows.compute(bucket + "|" + keyFor(remoteAddress), (k, old) ->
                old == null || !now.isBefore(old.start.plus(WINDOW)) ? new Window(now) : old);
        if (w.count.incrementAndGet() <= LIMIT) {
            return 0;
        }
        long millis = Duration.between(now, w.start.plus(WINDOW)).toMillis();
        return Math.max(1, (millis + 999) / 1000);
    }

    /** IPv4 address, or the first 64 bits of an IPv6 address. Unparseable input gets its own key. */
    static String keyFor(String remoteAddress) {
        if (remoteAddress == null) return "unknown";
        if (!remoteAddress.contains(":")) return remoteAddress;
        try {
            byte[] bytes = InetAddress.getByName(remoteAddress).getAddress();
            if (bytes.length != 16) return remoteAddress;
            StringBuilder sb = new StringBuilder("v6:");
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", bytes[i]));
            }
            return sb.toString();
        } catch (java.net.UnknownHostException e) {
            return remoteAddress;
        }
    }

    private void prune(Instant now) {
        Iterator<Map.Entry<String, Window>> it = windows.entrySet().iterator();
        while (it.hasNext()) {
            if (!now.isBefore(it.next().getValue().start.plus(WINDOW))) {
                it.remove();
            }
        }
    }

    private static final class Window {
        final Instant start;
        final AtomicInteger count = new AtomicInteger();

        Window(Instant start) {
            this.start = start;
        }
    }
}
