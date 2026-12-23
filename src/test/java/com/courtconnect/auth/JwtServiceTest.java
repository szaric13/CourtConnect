package com.courtconnect.auth;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final Duration ONE_HOUR = Duration.ofHours(1);
    private static final String SECRET = "a".repeat(32);

    @Test
    void generatedTokenIsValidForItsUserOnly() {
        JwtService service = new JwtService(SECRET, ONE_HOUR);

        String token = service.generateToken("strahinja");

        assertThat(service.extractUsername(token)).isEqualTo("strahinja");
        assertThat(service.isTokenValid(token, "strahinja")).isTrue();
        assertThat(service.isTokenValid(token, "luka")).isFalse();
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        String token = new JwtService("b".repeat(32), ONE_HOUR).generateToken("strahinja");

        assertThatThrownBy(() -> new JwtService(SECRET, ONE_HOUR).extractUsername(token))
                .isInstanceOf(SignatureException.class);
    }

    @Test
    void rejectsExpiredToken() {
        JwtService service = new JwtService(SECRET, Duration.ofMinutes(-1));
        String token = service.generateToken("strahinja");

        assertThatThrownBy(() -> service.extractUsername(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "too-short-secret"})
    void refusesMissingOrShortSecret(String secret) {
        assertThatThrownBy(() -> new JwtService(secret, ONE_HOUR))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void errorMessageDoesNotLeakSecret() {
        assertThatThrownBy(() -> new JwtService("too-short-secret", ONE_HOUR))
                .hasMessageNotContaining("too-short-secret");
    }
}
