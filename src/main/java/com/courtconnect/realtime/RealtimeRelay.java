package com.courtconnect.realtime;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.io.IOException;

/**
 * Carries realtime messages between server instances:
 * committed transaction -> Redis channel -> every instance -> its own WebSocket clients.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RealtimeRelay implements MessageListener {

    public static final String CHANNEL = "courtconnect:realtime";

    private final StringRedisTemplate redis;
    private final SimpMessagingTemplate messagingTemplate;
    private final SimpUserRegistry localUsers;
    private final ObjectMapper objectMapper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(RealtimeMessage message) throws JsonProcessingException {
        try {
            redis.convertAndSend(CHANNEL, objectMapper.writeValueAsString(message));
        } catch (DataAccessException ex) {
            // The change is already saved; at least clients of this instance get it
            log.warn("Redis is unavailable, delivering to local clients only: {}", ex.getMessage());
            deliver(message.destination(), message.payload(), message.formerPlayer());
        }
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            JsonNode json = objectMapper.readTree(message.getBody());
            deliver(json.get("destination").asText(), json.get("payload"), json.path("formerPlayer").asText(null));
        } catch (IOException ex) {
            log.error("Unreadable realtime message", ex);
        }
    }

    private void deliver(String destination, Object payload, String formerPlayer) {
        if (formerPlayer != null) {
            unsubscribe(formerPlayer, destination + "/chat");
        }
        messagingTemplate.convertAndSend(destination, payload);
    }

    /** Access is checked when a client subscribes, so losing it means ending the subscription. */
    private void unsubscribe(String username, String destination) {
        localUsers.findSubscriptions(subscription -> subscription.getDestination().equals(destination)
                && subscription.getSession().getUser().getName().equals(username)).forEach(subscription -> {
            SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.UNSUBSCRIBE);
            headers.setSessionId(subscription.getSession().getId());
            headers.setSubscriptionId(subscription.getId());
            messagingTemplate.getMessageChannel().send(
                    MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders()));
        });
    }
}
