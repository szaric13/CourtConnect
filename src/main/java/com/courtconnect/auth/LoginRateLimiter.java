package com.courtconnect.auth;

import com.courtconnect.exception.ApiException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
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
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginRateLimiter {

    static final int MAX_FAILURES_PER_ACCOUNT = 5;
    static final int MAX_FAILURES_PER_ADDRESS = 50;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    // INCR and EXPIRE in one step, so a counter can never be left without an expiry
    private static final RedisScript<Long> INCREMENT = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end
            return count
            """, Long.class);

    private final StringRedisTemplate redis;

    public void checkAllowed(String username, String address) {
        try {
            if (count(accountKey(username, address)) >= MAX_FAILURES_PER_ACCOUNT
                    || count(addressKey(address)) >= MAX_FAILURES_PER_ADDRESS) {
                throw ApiException.tooManyRequests("Too many failed logins, try again later");
            }
        } catch (DataAccessException ex) {
            log.warn("Login rate limit skipped, Redis is unavailable: {}", ex.getMessage());
        }
    }

    public void recordFailure(String username, String address) {
        try {
            for (String key : List.of(accountKey(username, address), addressKey(address))) {
                redis.execute(INCREMENT, List.of(key), String.valueOf(WINDOW.toSeconds()));
            }
        } catch (DataAccessException ex) {
            log.warn("Failed login not counted, Redis is unavailable: {}", ex.getMessage());
        }
    }

    public void reset(String username, String address) {
        try {
            redis.delete(accountKey(username, address));
        } catch (DataAccessException ex) {
            log.warn("Login counter not reset, Redis is unavailable: {}", ex.getMessage());
        }
    }

    private long count(String key) {
        String value = redis.opsForValue().get(key);
        return value == null ? 0 : Long.parseLong(value);
    }

    private static String accountKey(String username, String address) {
        return "login-failures:" + address + ":" + username.toLowerCase(Locale.ROOT);
    }

    private static String addressKey(String address) {
        return "login-failures:" + address;
    }
}
