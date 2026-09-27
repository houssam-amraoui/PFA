package com.recruitai.auth.service;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.recruitai.auth.config.AuthProperties;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserRole;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {
    @Test
    void issuesHs256TokenAcceptedByConfiguredDecoder() {
        String secret = "01234567890123456789012345678901";
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var properties = new AuthProperties("recruitai", "recruitai-web", secret,
                Duration.ofMinutes(10), Duration.ofDays(7), Duration.ofMinutes(30), Duration.ofHours(24), false,
                "v1", 12, 72, false, 10, 5, Duration.ofMinutes(15));
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        var service = new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(key)), decoder, properties,
                Clock.systemUTC());
        UUID userId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        var user = new UserAccount(userId, "Demo", "Candidate", "candidate@example.test", "hash",
                UserRole.CANDIDATE, true, Instant.parse("2026-09-01T00:00:00Z"), 3, 0);

        var token = service.decode(service.issue(user, sessionId));

        assertThat(token.getHeaders()).containsEntry("alg", "HS256");
        assertThat(token.getSubject()).isEqualTo(userId.toString());
        assertThat(token.getClaimAsString("role")).isEqualTo("CANDIDATE");
        assertThat(token.getClaimAsString("sid")).isEqualTo(sessionId.toString());
        assertThat(((Number) token.getClaim("sv")).longValue()).isEqualTo(3L);
    }
}
