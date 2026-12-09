package com.revisia.auth.security;

import com.revisia.auth.config.JwtProperties;
import com.revisia.auth.entity.UserAccount;
import com.revisia.auth.entity.UserRole;
import com.revisia.auth.service.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-with-at-least-32-bytes!";

    @Test
    void issuesHs256TokenWithExpectedClaims() {
        JwtService jwtService = new JwtService(new JwtProperties(SECRET, Duration.ofHours(8)));
        UserAccount user = new UserAccount(
                UUID.randomUUID(),
                "teacher1@revisia.local",
                "encoded-password",
                "Claire",
                "Martin",
                UserRole.TEACHER,
                Instant.now()
        );

        JwtService.IssuedToken issued = jwtService.issue(user);
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        Jws<Claims> parsed = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(issued.token());
        Claims claims = parsed.getPayload();

        assertThat(parsed.getHeader().getAlgorithm()).isEqualTo("HS256");
        assertThat(claims.getSubject()).isEqualTo(user.getId().toString());
        assertThat(claims.get("email", String.class)).isEqualTo("teacher1@revisia.local");
        assertThat(claims.get("role", String.class)).isEqualTo("TEACHER");
        assertThat(claims.get("firstName", String.class)).isEqualTo("Claire");
        assertThat(claims.get("lastName", String.class)).isEqualTo("Martin");
        assertThat(claims.getExpiration()).isAfter(new Date());
        assertThat(issued.expiresInSeconds()).isEqualTo(Duration.ofHours(8).toSeconds());
    }

    @Test
    void rejectsShortSecret() {
        assertThatThrownBy(() -> new JwtProperties("too-short", Duration.ofHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
