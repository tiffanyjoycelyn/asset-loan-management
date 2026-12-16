package com.assetloan.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class LoginAttemptServiceTest {

    private static final String KEY = "127.0.0.1|budi";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-16T02:00:00Z"));
    private final LoginAttemptService service = new LoginAttemptService(5, Duration.ofMinutes(15), clock);

    @Test
    void allowsAttemptsBelowTheLimit() {
        failTimes(4);

        assertFalse(service.lockRemaining(KEY).isPresent());
    }

    @Test
    void locksAfterTooManyFailures() {
        failTimes(5);

        assertTrue(service.lockRemaining(KEY).isPresent());
        assertFalse(service.lockRemaining("127.0.0.1|siti").isPresent(), "user lain tidak ikut terkunci");
    }

    @Test
    void unlocksAfterLockDuration() {
        failTimes(5);
        clock.advance(Duration.ofMinutes(15).plusSeconds(1));

        assertFalse(service.lockRemaining(KEY).isPresent());
    }

    @Test
    void successfulLoginResetsCounter() {
        failTimes(4);
        service.recordSuccess(KEY);
        failTimes(4);

        assertFalse(service.lockRemaining(KEY).isPresent());
    }

    private void failTimes(int times) {
        for (int i = 0; i < times; i++) {
            service.recordFailure(KEY);
        }
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        private MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
