package com.courtconnect.auth;

import com.courtconnect.common.RedisGuard;
import com.courtconnect.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * Limits failed logins per account and address, and per address alone.
 * Counters live in Redis, so the limit holds across all server instances.
 * If Redis is unavailable, logins are allowed: availability wins over limiting.
 */
@Component
@RequiredArgsConstructor
public class LoginRateLimiter {

    static final int MAX_FAILURES_PER_ACCOUNT = 5;
    static final int MAX_FAILURES_PER_ADDRESS = 50;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    // One step, so parallel guesses cannot all pass the check before any of them is counted,
    // and a counter can never be left without an expiry
    private static final RedisScript<Boolean> START_ATTEMPT = RedisScript.of("""
            for i, key in ipairs(KEYS) do
                if tonumber(redis.call('GET', key) or 0) >= tonumber(ARGV[i + 1]) then return false end
            end
            for _, key in ipairs(KEYS) do
                if redis.call('INCR', key) == 1 then redis.call('EXPIRE', key, ARGV[1]) end
            end
            return true
            """, Boolean.class);

    private static final RedisScript<Long> TAKE_BACK_ATTEMPT = RedisScript.of("""
            redis.call('DEL', KEYS[1])
            if redis.call('EXISTS', KEYS[2]) == 1 then return redis.call('DECR', KEYS[2]) end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;
    private final RedisGuard guard;

    /** Counts the attempt as failed until {@link #recordSuccess} says otherwise. */
    public void startAttempt(String username, String address) {
        boolean allowed = guard.get(() -> redis.execute(START_ATTEMPT, keys(username, address),
                String.valueOf(WINDOW.toSeconds()),
                String.valueOf(MAX_FAILURES_PER_ACCOUNT),
                String.valueOf(MAX_FAILURES_PER_ADDRESS)), true);
        if (!allowed) {
            throw ApiException.tooManyRequests("Too many failed logins, try again later");
        }
    }

    /** Clears the failures of the account; those of the address stay, without this attempt. */
    public void recordSuccess(String username, String address) {
        guard.run(() -> redis.execute(TAKE_BACK_ATTEMPT, keys(username, address)));
    }

    private static List<String> keys(String username, String address) {
        return List.of(accountKey(username, address), addressKey(address));
    }

    private static String accountKey(String username, String address) {
        return "login-failures:" + address + ":" + username.toLowerCase(Locale.ROOT);
    }

    private static String addressKey(String address) {
        return "login-failures:" + address;
    }
}
