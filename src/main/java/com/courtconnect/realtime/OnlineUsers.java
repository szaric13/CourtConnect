package com.courtconnect.realtime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.Duration;
import java.util.Set;

/**
 * Users with an open WebSocket connection on any instance. Redis keeps the time each user was
 * last seen; instances refresh their own users, so a crashed instance's users expire by themselves.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OnlineUsers {

    private static final String KEY = "online-users";
    private static final Duration TIMEOUT = Duration.ofSeconds(90);

    private final StringRedisTemplate redis;
    private final SimpUserRegistry localUsers;

    public Set<String> usernames() {
        try {
            redis.opsForZSet().removeRangeByScore(KEY, 0, System.currentTimeMillis() - TIMEOUT.toMillis());
            Set<String> usernames = redis.opsForZSet().range(KEY, 0, -1);
            return usernames == null ? Set.of() : usernames;
        } catch (DataAccessException ex) {
            log.warn("Online users unavailable: {}", ex.getMessage());
            return Set.of();
        }
    }

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        if (event.getUser() != null) {
            markOnline(event.getUser().getName());
        }
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        Principal user = event.getUser();
        if (user != null && !hasOtherLocalSession(user.getName(), event.getSessionId())) {
            try {
                // If the user is still connected to another instance, its next refresh adds them back
                redis.opsForZSet().remove(KEY, user.getName());
            } catch (DataAccessException ex) {
                log.warn("User not marked offline: {}", ex.getMessage());
            }
        }
    }

    @Scheduled(fixedRateString = "PT30S")
    void refresh() {
        localUsers.getUsers().forEach(user -> markOnline(user.getName()));
    }

    private boolean hasOtherLocalSession(String username, String closedSessionId) {
        SimpUser user = localUsers.getUser(username);
        return user != null && user.getSessions().stream().anyMatch(s -> !s.getId().equals(closedSessionId));
    }

    private void markOnline(String username) {
        try {
            redis.opsForZSet().add(KEY, username, System.currentTimeMillis());
        } catch (DataAccessException ex) {
            log.warn("User not marked online: {}", ex.getMessage());
        }
    }
}
