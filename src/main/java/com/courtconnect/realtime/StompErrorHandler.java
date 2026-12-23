package com.courtconnect.realtime;

import org.springframework.messaging.Message;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.StompSubProtocolErrorHandler;

/** Tells the client why its frame was refused, without leaking other internal errors. */
@Component
public class StompErrorHandler extends StompSubProtocolErrorHandler {

    @Override
    public Message<byte[]> handleClientMessageProcessingError(Message<byte[]> clientMessage, Throwable ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        boolean safe = cause instanceof AuthenticationException || cause instanceof AccessDeniedException;
        return super.handleClientMessageProcessingError(clientMessage,
                new IllegalStateException(safe ? cause.getMessage() : "Message could not be processed"));
    }
}
