package com.courtconnect.common;

import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RedisGuardTest {

    private Instant now = Instant.EPOCH;
    private final RedisGuard guard = new RedisGuard(() -> now);
    private final AtomicInteger attempts = new AtomicInteger();

    @Test
    void returnsResultWhileRedisWorks() {
        assertThat(guard.get(() -> "value", "fallback")).isEqualTo("value");
        assertThat(guard.run(attempts::incrementAndGet)).isTrue();
        assertThat(attempts).hasValue(1);
    }

    @Test
    void skipsRedisForAWhileAfterFailure() {
        assertThat(guard.run(this::fail)).isFalse();
        assertThat(guard.run(this::fail)).isFalse();
        assertThat(guard.get(() -> "value", "fallback")).isEqualTo("fallback");
        assertThat(attempts).hasValue(1);

        now = now.plus(RedisGuard.PAUSE);
        assertThat(guard.get(() -> "value", "fallback")).isEqualTo("value");
    }

    @Test
    void doesNotHideOtherErrors() {
        assertThatThrownBy(() -> guard.run(() -> {
            throw new IllegalStateException("bug");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(guard.get(() -> "value", "fallback")).isEqualTo("value");
    }

    private void fail() {
        attempts.incrementAndGet();
        throw new QueryTimeoutException("Redis command timed out");
    }
}
