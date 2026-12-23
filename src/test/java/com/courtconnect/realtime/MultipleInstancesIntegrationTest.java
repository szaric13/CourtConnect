package com.courtconnect.realtime;

import com.courtconnect.CourtconnectApplication;
import com.courtconnect.IntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.autoconfigure.data.redis.RedisConnectionDetails;
import org.springframework.boot.autoconfigure.jdbc.JdbcConnectionDetails;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/** Starts a second copy of the server on the same database and Redis. */
class MultipleInstancesIntegrationTest extends IntegrationTest {

    @LocalServerPort
    int port;
    @Autowired
    JdbcConnectionDetails database;
    @Autowired
    RedisConnectionDetails redisServer;

    @Test
    void clientsOnBothInstancesSeeTheSameScoreAndPresence() throws Exception {
        String ana = register("ana");
        String luka = register("luka");
        String match = startMatch(ana, luka);
        String scoreTopic = "/topic/match" + match.substring(match.lastIndexOf('/')) + "/score";

        try (var second = startSecondInstance();
             var anaClient = new StompTestClient(port, ana);
             var lukaClient = new StompTestClient(portOf(second), luka)) {
            var anaScores = anaClient.subscribe(scoreTopic);
            var lukaScores = lukaClient.subscribe(scoreTopic);

            get("/api/users/online", ana).andExpect(jsonPath("$", containsInAnyOrder("ana", "luka")));
            post(match + "/score", ana, Map.of("player", "ana", "points", 3)); // handled by the first instance

            for (var scores : new BlockingQueue[]{anaScores, lukaScores}) {
                JsonNode update = (JsonNode) scores.poll(5, TimeUnit.SECONDS);
                assertThat(update).isNotNull();
                assertThat(update.get("scoreTeamA").asInt()).isEqualTo(3);
                assertThat(update.get("revision").asLong()).isPositive();
                assertThat(scores.poll(300, TimeUnit.MILLISECONDS)).as("duplicate").isNull();
            }
        }
    }

    private ConfigurableApplicationContext startSecondInstance() {
        var redis = redisServer.getStandalone();
        return new SpringApplicationBuilder(CourtconnectApplication.class).run(
                "--server.port=0",
                "--courtconnect.jwt.secret=" + JWT_SECRET,
                "--spring.datasource.url=" + database.getJdbcUrl(),
                "--spring.datasource.username=" + database.getUsername(),
                "--spring.datasource.password=" + database.getPassword(),
                "--spring.data.redis.host=" + redis.getHost(),
                "--spring.data.redis.port=" + redis.getPort());
    }

    private static int portOf(ConfigurableApplicationContext context) {
        return Integer.parseInt(context.getEnvironment().getProperty("local.server.port"));
    }
}
