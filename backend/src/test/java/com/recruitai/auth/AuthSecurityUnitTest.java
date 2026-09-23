package com.recruitai.auth;

import com.recruitai.auth.config.AuthProperties;
import com.recruitai.auth.service.AuthRateLimiter;
import com.recruitai.auth.service.TokenSecrets;
import com.recruitai.common.exception.ApiException;
import java.time.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class AuthSecurityUnitTest {
    @Test
    void opaqueSecretsAreRandomAndHashDeterministicallyWithoutStoringPlaintext() {
        TokenSecrets secrets=new TokenSecrets();String first=secrets.create();String second=secrets.create();
        assertThat(first).isNotEqualTo(second).doesNotContain("=");
        assertThat(secrets.hash(first)).hasSize(32).isEqualTo(secrets.hash(first)).isNotEqualTo(secrets.hash(second));
    }

    @Test
    void loginLimiterUsesIndependentKeysAndReturnsRetryAfter() {
        Clock clock=Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"),ZoneOffset.UTC);
        AuthProperties properties=new AuthProperties("issuer","audience","01234567890123456789012345678901",
                Duration.ofMinutes(10),Duration.ofDays(7),Duration.ofMinutes(30),Duration.ofHours(24),false,
                "v1",12,72,true,2,1,Duration.ofMinutes(15));
        AuthRateLimiter limiter=new AuthRateLimiter(properties,clock);limiter.login("a");limiter.login("a");limiter.login("b");
        assertThatThrownBy(()->limiter.login("a")).isInstanceOfSatisfying(ApiException.class,error->{
            assertThat(error.code()).isEqualTo("RATE_LIMITED");assertThat(error.retryAfterSeconds()).isEqualTo(900);
        });
    }
}
