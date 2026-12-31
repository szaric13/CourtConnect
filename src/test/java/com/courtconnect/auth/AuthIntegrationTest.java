package com.courtconnect.auth;

import com.courtconnect.IntegrationTest;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthIntegrationTest extends IntegrationTest {

    @Test
    void registeredUserCanLogInAndUseToken() throws Exception {
        register("ana");

        String token = json(post("/api/auth/login", null, Map.of("username", "ana", "password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("ana"))).get("token").asText();

        get("/api/matches", token).andExpect(status().isOk());
    }

    @Test
    void passwordIsStoredHashed() throws Exception {
        register("ana");

        String stored = jdbc.queryForObject("SELECT password FROM users WHERE username = 'ana'", String.class);

        assertThat(stored).startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void protectedRouteRejectsMissingAndInvalidToken() throws Exception {
        for (String token : new String[]{null, "not-a-jwt"}) {
            get("/api/matches", token)
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON));
        }
    }

    @Test
    void staleTokenDoesNotBlockLogin() throws Exception {
        register("ana");

        post("/api/auth/login", "not-a-jwt", Map.of("username", "ana", "password", PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    void usernamesAreUniqueIgnoringCase() throws Exception {
        register("ana");

        post("/api/auth/register", null, Map.of(
                "username", "ANA", "password", PASSWORD, "email", "other@example.com"))
                .andExpect(status().isConflict());
    }

    @Test
    void loginIgnoresUsernameCase() throws Exception {
        register("Ana");

        String token = json(post("/api/auth/login", null, Map.of("username", "aNA", "password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("Ana"))).get("token").asText();

        get("/api/users/me", token).andExpect(jsonPath("$.username").value("Ana"));
    }

    /** The database allows such accounts, so each must still reach its own. */
    @Test
    void loginNeverGuessesBetweenNamesThatDifferOnlyInCase() throws Exception {
        register("ana");
        register("luka");
        jdbc.update("UPDATE users SET username = 'ANA' WHERE username = 'luka'");

        for (String username : new String[]{"ana", "ANA"}) {
            post("/api/auth/login", null, Map.of("username", username, "password", PASSWORD))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.username").value(username));
        }
        post("/api/auth/login", null, Map.of("username", "Ana", "password", PASSWORD))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void repeatedFailuresBlockLoginForThatAccountOnly() throws Exception {
        register("ana");
        register("luka");

        for (int i = 0; i < LoginRateLimiter.MAX_FAILURES_PER_ACCOUNT; i++) {
            post("/api/auth/login", null, Map.of("username", "ana", "password", "wrong"))
                    .andExpect(status().isUnauthorized());
        }

        post("/api/auth/login", null, Map.of("username", "ana", "password", PASSWORD))
                .andExpect(status().isTooManyRequests());
        post("/api/auth/login", null, Map.of("username", "luka", "password", PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    void guessingInParallelDoesNotGetAroundTheLimit() throws Exception {
        register("ana");

        List<Callable<Integer>> guesses = Collections.nCopies(30, () ->
                post("/api/auth/login", null, Map.of("username", "ana", "password", "wrong"))
                        .andReturn().getResponse().getStatus());
        List<Integer> statuses = new ArrayList<>();
        try (var executor = Executors.newFixedThreadPool(guesses.size())) {
            for (var guess : executor.invokeAll(guesses)) {
                statuses.add(guess.get());
            }
        }

        assertThat(statuses).containsOnly(401, 429);
        assertThat(Collections.frequency(statuses, 401)).isEqualTo(LoginRateLimiter.MAX_FAILURES_PER_ACCOUNT);
    }

    @Test
    void successfulLoginsDoNotCountTowardsTheLimit() throws Exception {
        register("ana");

        for (int i = 0; i <= LoginRateLimiter.MAX_FAILURES_PER_ADDRESS; i++) {
            post("/api/auth/login", null, Map.of("username", "ana", "password", PASSWORD))
                    .andExpect(status().isOk());
        }
    }
}
