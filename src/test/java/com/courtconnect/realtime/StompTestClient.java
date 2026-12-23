package com.courtconnect.realtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Small STOMP client that collects received messages and the server's ERROR frame. */
public class StompTestClient implements AutoCloseable {

    private final BlockingQueue<String> errors = new LinkedBlockingQueue<>();
    private final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
    private StompSession session;

    public StompTestClient(int port, String token) {
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setObjectMapper(new ObjectMapper());
        client.setMessageConverter(converter);

        StompHeaders headers = new StompHeaders();
        if (token != null) {
            headers.add("Authorization", "Bearer " + token);
        }
        var connecting = client.connectAsync("ws://localhost:" + port + "/ws/websocket",
                new WebSocketHttpHeaders(), headers, new StompSessionHandlerAdapter() {
                    @Override
                    public void handleFrame(StompHeaders headers, Object payload) {
                        errors.add(String.valueOf(headers.getFirst("message")));
                    }
                });
        try {
            session = connecting.get(5, TimeUnit.SECONDS);
        } catch (Exception ex) {
            session = null; // refused; the reason is in errors
        }
    }

    public boolean isConnected() {
        return session != null && session.isConnected();
    }

    public BlockingQueue<JsonNode> subscribe(String destination) throws InterruptedException {
        BlockingQueue<JsonNode> received = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return JsonNode.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                received.add((JsonNode) payload);
            }
        });
        Thread.sleep(200); // the simple broker does not confirm subscriptions
        return received;
    }

    public void send(String destination, Object payload) {
        session.send(destination, payload);
    }

    public String nextError() throws InterruptedException {
        return errors.poll(5, TimeUnit.SECONDS);
    }

    @Override
    public void close() {
        if (isConnected()) {
            session.disconnect();
        }
        client.stop();
    }
}
