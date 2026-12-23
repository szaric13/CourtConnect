package com.courtconnect.auth;

import com.courtconnect.IntegrationTest;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;

import java.util.Map;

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
}
