package com.courtconnect.exception;

import com.courtconnect.IntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ErrorHandlingIntegrationTest extends IntegrationTest {

    @Test
    void duplicateUsernameIsConflictWithoutSql() throws Exception {
        register("ana");

        post("/api/auth/register", null, Map.of(
                "username", "ana", "password", PASSWORD, "email", "other@example.com"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Username is already taken"))
                .andExpect(content().string(not(containsString("insert"))));
    }

    @Test
    void loginDoesNotRevealWhetherUserExists() throws Exception {
        register("ana");

        for (String username : new String[]{"ana", "nobody"}) {
            post("/api/auth/login", null, Map.of("username", username, "password", "wrong"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value("Invalid username or password"));
        }
    }

    @Test
    void registrationReportsInvalidFields() throws Exception {
        post("/api/auth/register", null, Map.of(
                "username", "a!", "password", "short", "email", "nope", "heightCm", 20))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.username").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.heightCm").exists());
    }

    @Test
    void matchMustBeInFutureWithKnownSkillLevel() throws Exception {
        String ana = register("ana");

        post("/api/matches", ana, Map.of("court", "K", "dateTime", "2001-01-01T10:00:00Z",
                "playersNeeded", 4, "skillLevel", "BEGINNER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.dateTime").exists());
        post("/api/matches", ana, Map.of("court", "K", "dateTime", "2099-01-01T10:00:00Z",
                "playersNeeded", 4, "skillLevel", "banana"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void mistypedYearIsRejected() throws Exception {
        String ana = register("ana");

        for (String date : new String[]{"+20277-01-01T10:00:00Z", "+999999-01-01T10:00:00Z"}) {
            post("/api/matches", ana, Map.of("court", "K", "dateTime", date,
                    "playersNeeded", 4, "skillLevel", "BEGINNER"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("Match date is too far in the future"));
        }
    }

    @Test
    void unknownResourcesAreNotFound() throws Exception {
        String ana = register("ana");

        get("/api/matches/999", ana).andExpect(status().isNotFound());
        get("/api/users/nobody/stats", ana).andExpect(status().isNotFound());
        get("/api/nope", ana).andExpect(status().isNotFound());
        get("/api/matches/abc", ana).andExpect(status().isBadRequest());
    }
}
