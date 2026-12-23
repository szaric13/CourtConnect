package com.courtconnect.user;

import com.courtconnect.IntegrationTest;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlayerStatsIntegrationTest extends IntegrationTest {

    @Test
    void playersGetOnlyTheirOwnPoints() throws Exception {
        String ana = register("ana");
        String luka = register("luka");
        String marko = register("marko");
        String petar = register("petar");
        String match = createMatch(ana, 4);
        String[] players = {ana, marko, luka, petar};
        for (int i = 1; i < 4; i++) {
            post(match + "/join", players[i]);
        }
        for (int i = 0; i < 4; i++) {
            post(match + (i < 2 ? "/team/A" : "/team/B"), players[i]);
        }
        for (String player : players) {
            post(match + "/ready", player);
        }
        score(match, ana, "ana", 3);
        score(match, ana, "marko", 2);
        score(match, ana, "luka", 1);
        post(match + "/finish", ana).andExpect(jsonPath("$.status").value("FINISHED"));

        get("/api/users/ana/stats", ana)
                .andExpect(jsonPath("$.wins").value(1))
                .andExpect(jsonPath("$.totalPoints").value(3));
        get("/api/users/marko/stats", ana).andExpect(jsonPath("$.totalPoints").value(2));
        get("/api/users/petar/stats", ana)
                .andExpect(jsonPath("$.losses").value(1))
                .andExpect(jsonPath("$.totalPoints").value(0));

        get("/api/users/ranking?size=3", ana)
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content.length()").value(3))
                .andExpect(jsonPath("$.content[0].rank").value(1))
                .andExpect(jsonPath("$.content[0].player.username").value("ana"))
                .andExpect(jsonPath("$.content[1].player.username").value("marko"));
        get("/api/users/ranking?size=3&page=1", ana)
                .andExpect(jsonPath("$.content[0].rank").value(4));
    }

    @Test
    void drawCountsAsPlayedGame() throws Exception {
        String ana = register("ana");
        String luka = register("luka");
        String match = startMatch(ana, luka);
        post(match + "/finish", ana).andExpect(status().isOk());

        get("/api/users/ana/stats", ana)
                .andExpect(jsonPath("$.gamesPlayed").value(1))
                .andExpect(jsonPath("$.draws").value(1))
                .andExpect(jsonPath("$.wins").value(0));
    }

    @Test
    void playersWithoutMatchesAreNotRanked() throws Exception {
        get("/api/users/ranking", register("ana")).andExpect(jsonPath("$.totalElements").value(0));
        get("/api/users/ranking?size=1000", register("luka")).andExpect(status().isBadRequest());
    }

    @Test
    void matchesFinishedAtTheSameTimeAreAllCounted() throws Exception {
        String ana = register("ana");
        String luka = register("luka");
        String[] matches = new String[10];
        for (int i = 0; i < matches.length; i++) {
            matches[i] = startMatch(ana, luka);
            score(matches[i], ana, "ana", 2);
        }

        CompletableFuture<?>[] finishes = new CompletableFuture[matches.length];
        for (int i = 0; i < matches.length; i++) {
            String match = matches[i];
            finishes[i] = CompletableFuture.runAsync(() -> {
                try {
                    post(match + "/finish", ana).andExpect(status().isOk());
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
            });
        }
        CompletableFuture.allOf(finishes).join();

        var stats = json(get("/api/users/ana/stats", ana));
        assertThat(stats.get("wins").asInt()).isEqualTo(10);
        assertThat(stats.get("totalPoints").asInt()).isEqualTo(20);
    }

    @Test
    void profileUpdateKeepsStatistics() throws Exception {
        String ana = register("ana");
        String match = startMatch(ana, register("luka"));
        score(match, ana, "ana", 3);
        post(match + "/finish", ana);

        send(HttpMethod.PUT, "/api/users/me", ana, Map.of("position", "PG", "heightCm", 182))
                .andExpect(status().isOk());
        get("/api/users/me", ana)
                .andExpect(jsonPath("$.position").value("PG"))
                .andExpect(jsonPath("$.heightCm").value(182))
                .andExpect(jsonPath("$.totalPoints").value(3));
        send(HttpMethod.PUT, "/api/users/me", ana, Map.of("heightCm", 20)).andExpect(status().isBadRequest());
    }

    private void score(String match, String token, String player, int points) throws Exception {
        post(match + "/score", token, Map.of("player", player, "points", points)).andExpect(status().isOk());
    }
}
