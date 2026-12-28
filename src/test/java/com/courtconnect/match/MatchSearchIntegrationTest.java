package com.courtconnect.match;

import com.courtconnect.IntegrationTest;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MatchSearchIntegrationTest extends IntegrationTest {

    @Autowired
    EntityManagerFactory entityManagerFactory;

    @Test
    void filtersAndSortsMatches() throws Exception {
        String ana = register("ana");
        create(ana, "Kalemegdan", "2099-01-02T10:00:00Z", "BEGINNER");
        create(ana, "Tašmajdan", "2099-01-01T10:00:00Z", "ADVANCED");
        create(ana, "Kalemegdan 100%", "2099-01-03T10:00:00Z", "ADVANCED");
        post("/api/matches/1/cancel", ana);

        get("/api/matches", ana)
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].court").value("Tašmajdan"));
        get("/api/matches?order=DESC&size=1", ana)
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].court").value("Kalemegdan 100%"));
        assertTotal(ana, "status=OPEN,FULL", 2);
        assertTotal(ana, "status=CANCELLED", 1);
        assertTotal(ana, "skillLevel=ADVANCED", 2);
        assertTotal(ana, "from=2099-01-02T00:00:00Z&to=2099-01-03T00:00:00Z", 1);
        assertTotal(ana, "court=KALEM", 2);
        assertTotal(ana, "court=_", 0);
        get("/api/matches?status=nope", ana).andExpect(status().isBadRequest());
        get("/api/matches?size=101", ana).andExpect(status().isBadRequest());
    }

    @Test
    void findsMatchesOfOnePlayer() throws Exception {
        String ana = register("ana");
        String luka = register("luka");
        create(ana, "Kalemegdan", "2099-01-01T10:00:00Z", "BEGINNER");
        create(luka, "Ada", "2099-01-02T10:00:00Z", "BEGINNER");
        post("/api/matches/1/join", luka).andExpect(status().isOk());

        assertTotal(ana, "player=ana", 1);
        assertTotal(ana, "player=luka", 2);
        assertTotal(ana, "player=luka&court=ada", 1);
        assertTotal(ana, "player=nobody", 0);
        get("/api/matches?player=ana", luka).andExpect(jsonPath("$.content[0].participantCount").value(2));
    }

    @Test
    void numberOfQueriesDoesNotGrowWithNumberOfMatches() throws Exception {
        String ana = register("ana");
        create(ana, "K", "2099-01-01T10:00:00Z", "BEGINNER");
        long queriesForOne = countQueries(ana);
        for (int i = 0; i < 15; i++) {
            create(register("player" + i), "K", "2099-01-01T10:00:00Z", "BEGINNER");
        }

        assertThat(countQueries(ana)).isEqualTo(queriesForOne);
    }

    @Test
    void apiDocumentationIsPublic() throws Exception {
        get("/v3/api-docs", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/matches']").exists());
        get("/swagger-ui/index.html", null).andExpect(status().isOk());
    }

    @Test
    void healthIsPublicButOtherActuatorEndpointsAreNot() throws Exception {
        get("/actuator/health/readiness", null).andExpect(jsonPath("$.status").value("UP"));
        get("/actuator/env", null).andExpect(status().isUnauthorized());
        get("/api/unknown", null).andExpect(status().isUnauthorized());
    }

    private long countQueries(String token) throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        get("/api/matches", token).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    private void assertTotal(String token, String query, int expected) throws Exception {
        get("/api/matches?" + query, token).andExpect(jsonPath("$.totalElements").value(expected));
    }

    private void create(String token, String court, String dateTime, String skillLevel) throws Exception {
        post("/api/matches", token, Map.of("court", court, "dateTime", dateTime,
                "playersNeeded", 4, "skillLevel", skillLevel)).andExpect(status().isCreated());
    }
}
