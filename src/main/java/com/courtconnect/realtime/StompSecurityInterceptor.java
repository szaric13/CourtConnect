package com.courtconnect.realtime;

import com.courtconnect.auth.TokenAuthenticator;
import com.courtconnect.match.MatchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Authenticates STOMP connections and checks every frame a client sends.
 * Anything not explicitly allowed is refused, including wildcard subscriptions
 * and messages sent straight to a topic.
 */
@Component
@RequiredArgsConstructor
public class StompSecurityInterceptor implements ChannelInterceptor {

    private static final Pattern MATCH_TOPIC = Pattern.compile("/topic/match/(\\d{1,18})(/score|/chat)?");

    private final TokenAuthenticator tokenAuthenticator;
    private final MatchRepository matchRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        // getAccessor returns the live headers; wrap() would copy them and lose the user
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        StompCommand command = accessor == null ? null : accessor.getCommand();
        if (command == null) {
            return message; // heartbeat
        }

        switch (command) {
            case CONNECT, STOMP ->
                    accessor.setUser(tokenAuthenticator.authenticate(accessor.getFirstNativeHeader("Authorization")));
            case SUBSCRIBE -> checkSubscribe(accessor.getDestination(), accessor.getUser());
            case SEND -> checkSend(accessor.getDestination(), accessor.getUser());
            default -> { }
        }
        return message;
    }

    private void checkSubscribe(String destination, Principal user) {
        requireUser(user);
        if ("/user/queue/errors".equals(destination)) {
            return;
        }
        Matcher topic = MATCH_TOPIC.matcher(destination == null ? "" : destination);
        if (!topic.matches()) {
            throw new AccessDeniedException("Unknown destination");
        }
        boolean chat = "/chat".equals(topic.group(2));
        if (chat && !matchRepository.isParticipant(Long.parseLong(topic.group(1)), user.getName())) {
            throw new AccessDeniedException("Only match participants can read the chat");
        }
    }

    private void checkSend(String destination, Principal user) {
        requireUser(user);
        if (destination == null || !destination.startsWith("/app/")) {
            throw new AccessDeniedException("Clients cannot publish to this destination");
        }
    }

    private void requireUser(Principal user) {
        if (user == null) {
            throw new AccessDeniedException("Not authenticated");
        }
    }
}
