package com.courtconnect.realtime;

/**
 * Publish with ApplicationEventPublisher inside a transaction. The payload reaches
 * WebSocket clients of every server instance, but only if the transaction commits.
 */
public record RealtimeMessage(String destination, Object payload) {

    public static RealtimeMessage match(Long matchId, Object payload) {
        return new RealtimeMessage("/topic/match/" + matchId, payload);
    }

    public static RealtimeMessage score(Long matchId, Object payload) {
        return new RealtimeMessage("/topic/match/" + matchId + "/score", payload);
    }

    public static RealtimeMessage chat(Long matchId, Object payload) {
        return new RealtimeMessage("/topic/match/" + matchId + "/chat", payload);
    }
}
