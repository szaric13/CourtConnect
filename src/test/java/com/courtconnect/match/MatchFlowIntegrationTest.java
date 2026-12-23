package com.courtconnect.match;

import com.courtconnect.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MatchFlowIntegrationTest extends IntegrationTest {

    @Test
    void matchGoesFromOpenToFinished() throws Exception {
        String ana = register("ana");
        String luka = register("luka");

        String match = "/api/matches/" + json(post("/api/matches", ana, Map.of(
                "court", "Kalemegdan", "dateTime", "2099-07-20T18:00:00Z",
                "playersNeeded", 2, "skillLevel", "Intermediate"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))).get("id").asLong();

        post(match + "/join", luka).andExpect(jsonPath("$.status").value("FULL"));
        post(match + "/team/A", ana).andExpect(status().isOk());
        post(match + "/team/B", luka).andExpect(status().isOk());
        post(match + "/ready", ana).andExpect(jsonPath("$.status").value("FULL"));
        post(match + "/ready", luka).andExpect(jsonPath("$.status").value("LIVE"));
        post(match + "/score", ana, Map.of("team", "A", "points", 3))
                .andExpect(jsonPath("$.scoreTeamA").value(3));
        post(match + "/finish", ana).andExpect(jsonPath("$.status").value("FINISHED"));

        get("/api/users/ana/stats", ana).andExpect(jsonPath("$.wins").value(1));
        get("/api/users/luka/stats", ana).andExpect(jsonPath("$.losses").value(1));
    }

    @Test
    void otherPlayersCannotControlTheMatch() throws Exception {
        String ana = register("ana");
        String luka = register("luka");
        String match = createMatch(ana, 4);

        post(match + "/cancel", luka).andExpect(status().isForbidden());
        post(match + "/score", luka, Map.of("team", "A", "points", 3)).andExpect(status().isForbidden());
        post(match + "/team/B", luka).andExpect(status().isForbidden());

        post(match + "/cancel", ana).andExpect(jsonPath("$.status").value("CANCELLED"));
    }
}
