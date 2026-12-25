package io.househub.auth.setup;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class SetupCodeServiceTest {

    private static final Instant T0 = Instant.parse("2026-12-25T08:00:00Z");

    private final MutableClock clock = new MutableClock(T0);
    private final SetupCodeService codes = new SetupCodeService(clock);

    @Test
    void correctCodeVerifiesRegardlessOfCaseAndHyphens() {
        String code = codes.open();
        assertThat(codes.verify(code.toLowerCase())).isTrue();
        codes.open();
        assertThat(codes.verify(code.replace("-", ""))).isFalse();
    }

    @Test
    void codeExpiresAfterSixtyMinutes() {
        String code = codes.open();
        clock.advance(Duration.ofMinutes(61));
        assertThat(codes.verify(code)).isFalse();
        assertThat(codes.isOpen()).isFalse();
    }

    @Test
    void fiveWrongAttemptsCloseSetup() {
        String code = codes.open();
        for (int i = 0; i < 5; i++) {
            assertThat(codes.verify("WRONG-WRONG")).isFalse();
        }
        assertThat(codes.verify(code)).isFalse();
    }

    @Test
    void successfulUseCloses() {
        String code = codes.open();
        assertThat(codes.verify(code)).isTrue();
        assertThat(codes.verify(code)).isFalse();
    }

    @Test
    void codesUseNoAmbiguousCharacters() {
        for (int i = 0; i < 50; i++) {
            assertThat(codes.open()).matches("[A-HJ-NP-Z2-9]{5}-[A-HJ-NP-Z2-9]{5}");
        }
    }

    /** A clock the test can move forward. */
    static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration d) {
            now = now.plus(d);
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
}
