package com.courtconnect.realtime;

import com.courtconnect.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WebSocketIntegrationTest extends IntegrationTest {

    @LocalServerPort
    int port;

    String ana;
    String luka;
    String outsider;
    String match;
    String topic;
    long matchId;

    @BeforeEach
    void createMatchWithTwoPlayers() throws Exception {
        ana = register("ana");
        luka = register("luka");
        outsider = register("outsider");
        match = createMatch(ana, 4);
        matchId = Long.parseLong(match.substring(match.lastIndexOf('/') + 1));
        topic = "/topic/match/" + matchId;
        post(match + "/join", luka).andExpect(status().isOk());
    }

    @Test
    void participantsExchangeChatMessages() throws Exception {
        try (var anaClient = new StompTestClient(port, ana); var lukaClient = new StompTestClient(port, luka)) {
            var received = lukaClient.subscribe(topic + "/chat");

            anaClient.send("/app/chat.sendMessage", Map.of("matchId", matchId, "content", "ajde switch"));

            JsonNode message = received.poll(5, TimeUnit.SECONDS);
            assertThat(message).isNotNull();
            assertThat(message.get("username").asText()).isEqualTo("ana");
            assertThat(message.get("content").asText()).isEqualTo("ajde switch");
        }
        get(match + "/chat/history", luka).andExpect(jsonPath("$[0].content").value("ajde switch"));
        get(match + "/chat/history", outsider).andExpect(status().isForbidden());
    }

    @Test
    void invalidChatMessageIsReportedToSender() throws Exception {
        try (var client = new StompTestClient(port, ana)) {
            var errors = client.subscribe("/user/queue/errors");

            client.send("/app/chat.sendMessage", Map.of("matchId", matchId, "content", " "));

            assertThat(errors.poll(5, TimeUnit.SECONDS)).isNotNull();
        }
    }

    @Test
    void outsiderCannotSendChatMessage() throws Exception {
        try (var client = new StompTestClient(port, outsider)) {
            var errors = client.subscribe("/user/queue/errors");

            client.send("/app/chat.sendMessage", Map.of("matchId", matchId, "content", "hej"));

            JsonNode error = errors.poll(5, TimeUnit.SECONDS);
            assertThat(error).isNotNull();
            assertThat(error.get("message").asText()).contains("participants");
        }
    }

    @Test
    void connectionWithoutValidTokenIsRefused() throws Exception {
        for (String token : new String[]{null, "not-a-jwt"}) {
            try (var client = new StompTestClient(port, token)) {
                assertThat(client.isConnected()).isFalse();
            }
        }
    }

    @Test
    void clientCannotPublishDirectlyToTopic() throws Exception {
        try (var lukaClient = new StompTestClient(port, luka); var forger = new StompTestClient(port, ana)) {
            var received = lukaClient.subscribe(topic + "/chat");

            forger.send(topic + "/chat", Map.of("username", "luka", "content", "forged"));

            assertThat(forger.nextError()).contains("cannot publish");
            assertThat(received.poll(500, TimeUnit.MILLISECONDS)).isNull();
        }
    }

    @Test
    void outsiderCannotReadChatOrUseWildcards() throws Exception {
        for (String destination : new String[]{topic + "/chat", "/topic/**", "/topic/match/*/chat"}) {
            try (var client = new StompTestClient(port, outsider)) {
                client.subscribe(destination);
                assertThat(client.nextError()).as(destination).isNotNull();
            }
        }
    }

    @Test
    void playerWhoLeavesStopsReceivingChat() throws Exception {
        try (var anaClient = new StompTestClient(port, ana); var lukaClient = new StompTestClient(port, luka)) {
            var anaChat = anaClient.subscribe(topic + "/chat");
            var lukaChat = lukaClient.subscribe(topic + "/chat");
            var lukaLobby = lukaClient.subscribe(topic);

            post(match + "/leave", luka).andExpect(status().isOk());
            assertThat(lukaLobby.poll(5, TimeUnit.SECONDS)).isNotNull();
            anaClient.send("/app/chat.sendMessage", Map.of("matchId", matchId, "content", "he is gone"));

            assertThat(anaChat.poll(5, TimeUnit.SECONDS)).isNotNull();
            assertThat(lukaChat.poll(500, TimeUnit.MILLISECONDS)).isNull();
            assertThat(lukaClient.isConnected()).isTrue();
        }
    }

    @Test
    void lobbyChangesArePushedToAnySignedInUser() throws Exception {
        try (var client = new StompTestClient(port, outsider)) {
            var received = client.subscribe(topic);

            post(match + "/leave", luka).andExpect(status().isOk());

            JsonNode update = received.poll(5, TimeUnit.SECONDS);
            assertThat(update).isNotNull();
            assertThat(update.get("participantCount").asInt()).isEqualTo(1);
        }
    }
}
