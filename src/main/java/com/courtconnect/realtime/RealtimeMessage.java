package com.courtconnect.realtime;

/**
 * Publish with ApplicationEventPublisher inside a transaction. The payload reaches
 * WebSocket clients of every server instance, but only if the transaction commits.
 *
 * @param formerPlayer someone who just left the match and must stop receiving its chat, or null
 */
public record RealtimeMessage(String destination, Object payload, String formerPlayer) {

    private RealtimeMessage(String destination, Object payload) {
        this(destination, payload, null);
    }

    public static RealtimeMessage match(Long matchId, Object payload) {
        return new RealtimeMessage("/topic/match/" + matchId, payload);
    }

    public static RealtimeMessage playerLeft(Long matchId, Object payload, String username) {
        return new RealtimeMessage("/topic/match/" + matchId, payload, username);
    }

    public static RealtimeMessage score(Long matchId, Object payload) {
        return new RealtimeMessage("/topic/match/" + matchId + "/score", payload);
    }

    public static RealtimeMessage chat(Long matchId, Object payload) {
        return new RealtimeMessage("/topic/match/" + matchId + "/chat", payload);
    }
}
