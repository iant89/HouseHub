package io.househub.core.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class RateLimiterTest {

    private static final Instant T0 = Instant.parse("2026-12-25T09:00:00Z");

    @Test
    void allowsTheLimitThenRefuses() {
        Clock clock = Clock.fixed(T0, ZoneOffset.UTC);
        RateLimiter limiter = new RateLimiter(clock);
        for (int i = 0; i < RateLimiter.LIMIT; i++) {
            assertThat(limiter.retryAfterSeconds("10.0.0.5")).isZero();
        }
        assertThat(limiter.retryAfterSeconds("10.0.0.5")).isEqualTo(RateLimiter.WINDOW.toSeconds());
    }

    @Test
    void keysAreIndependent() {
        RateLimiter limiter = new RateLimiter(Clock.fixed(T0, ZoneOffset.UTC));
        for (int i = 0; i <= RateLimiter.LIMIT; i++) {
            limiter.retryAfterSeconds("10.0.0.5");
        }
        assertThat(limiter.retryAfterSeconds("10.0.0.6")).isZero();
    }

    @Test
    void windowResetsAfterTheWindow() {
        MutableClock clock = new MutableClock(T0);
        RateLimiter limiter = new RateLimiter(clock);
        for (int i = 0; i <= RateLimiter.LIMIT; i++) {
            limiter.retryAfterSeconds("k");
        }
        clock.now = T0.plus(RateLimiter.WINDOW);
        assertThat(limiter.retryAfterSeconds("k")).isZero();
    }

    static final class MutableClock extends Clock {
        Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void retryAfterIsRoundedUpMidWindow() {
        MutableClock clock = new MutableClock(T0);
        RateLimiter limiter = new RateLimiter(clock);
        for (int i = 0; i <= RateLimiter.LIMIT; i++) {
            limiter.retryAfterSeconds("k");
        }
        clock.now = T0.plusMillis(1);
        assertThat(limiter.retryAfterSeconds("k")).isEqualTo(RateLimiter.WINDOW.toSeconds());
    }

    @Test
    void ipv6ClientsShareTheSixtyFourBitPrefix() {
        assertThat(RateLimiter.keyFor("2001:db8:0:1::1")).isEqualTo(RateLimiter.keyFor("2001:db8:0:1:ffff::9"));
        assertThat(RateLimiter.keyFor("2001:db8:0:1::1")).isNotEqualTo(RateLimiter.keyFor("2001:db8:0:2::1"));
    }
}
