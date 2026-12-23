package com.courtconnect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the whole application against real PostgreSQL and Redis containers.
 * The containers are shared by all test classes and removed when the JVM exits.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
public abstract class IntegrationTest {

    protected static final String PASSWORD = "correct-horse-1";

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @ServiceConnection(name = "redis")
    static final GenericContainer<?> REDIS = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    /** Random, but the same for the whole test run. */
    protected static final String JWT_SECRET = UUID.randomUUID() + "-" + UUID.randomUUID();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("courtconnect.jwt.secret", () -> JWT_SECRET);
    }

    static {
        POSTGRES.start();
        REDIS.start();
    }

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected StringRedisTemplate redis;

    @BeforeEach
    void cleanState() {
        redis.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushAll();
            return null;
        });
        jdbc.execute("TRUNCATE users, matches RESTART IDENTITY CASCADE");
    }

    /** Registers a user and returns their token. */
    protected String register(String username) throws Exception {
        return json(send(HttpMethod.POST, "/api/auth/register", null, Map.of(
                "username", username, "password", PASSWORD, "email", username + "@example.com"))
                .andExpect(status().is2xxSuccessful())).get("token").asText();
    }

    /** Creates a match and returns its path, for example /api/matches/1. */
    protected String createMatch(String token, int playersNeeded) throws Exception {
        return "/api/matches/" + json(post("/api/matches", token, Map.of(
                "court", "Kalemegdan", "dateTime", "2099-07-20T18:00:00Z",
                "playersNeeded", playersNeeded, "skillLevel", "INTERMEDIATE"))
                .andExpect(status().is2xxSuccessful())).get("id").asLong();
    }

    /** Creates a live match between two players: the first in team A, the second in team B. */
    protected String startMatch(String tokenA, String tokenB) throws Exception {
        String match = createMatch(tokenA, 2);
        post(match + "/join", tokenB);
        post(match + "/team/A", tokenA);
        post(match + "/team/B", tokenB);
        post(match + "/ready", tokenA);
        post(match + "/ready", tokenB).andExpect(jsonPath("$.status").value("LIVE"));
        return match;
    }

    protected ResultActions get(String path, String token) throws Exception {
        return send(HttpMethod.GET, path, token, null);
    }

    protected ResultActions post(String path, String token) throws Exception {
        return send(HttpMethod.POST, path, token, null);
    }

    protected ResultActions post(String path, String token, Object body) throws Exception {
        return send(HttpMethod.POST, path, token, body);
    }

    protected ResultActions send(HttpMethod method, String path, String token, Object body) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, path);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(builder);
    }

    protected JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
