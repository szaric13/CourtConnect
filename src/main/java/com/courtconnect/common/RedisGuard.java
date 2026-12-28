package com.courtconnect.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.function.Supplier;

/**
 * Runs Redis commands the application can live without. After a failure Redis is skipped for a
 * few seconds, so during an outage requests do not wait for a timeout one after another.
 */
@Slf4j
@Component
public class RedisGuard {

    static final Duration PAUSE = Duration.ofSeconds(5);

    private final InstantSource clock;
    private volatile Instant pausedUntil = Instant.MIN;

    public RedisGuard() {
        this(InstantSource.system());
    }

    RedisGuard(InstantSource clock) {
        this.clock = clock;
    }

    /** Returns false if the command did not run. */
    public boolean run(Runnable command) {
        return get(() -> {
            command.run();
            return true;
        }, false);
    }

    public <T> T get(Supplier<T> command, T fallback) {
        if (clock.instant().isBefore(pausedUntil)) {
            return fallback;
        }
        try {
            return command.get();
        } catch (DataAccessException ex) {
            pausedUntil = clock.instant().plus(PAUSE);
            log.warn("Redis is unavailable, skipping it for {} s: {}", PAUSE.toSeconds(), ex.getMessage());
            return fallback;
        }
    }
}
