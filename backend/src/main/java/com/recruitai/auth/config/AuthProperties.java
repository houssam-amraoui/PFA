package com.recruitai.auth.config;

import jakarta.validation.constraints.*;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("recruitai.auth")
public record AuthProperties(@NotBlank String issuer, @NotBlank String audience,
        @Size(min=32) String signingSecret, @NotNull Duration accessTokenLifetime,
        @NotNull Duration refreshTokenLifetime, @NotNull Duration passwordResetLifetime,
        @NotNull Duration verificationTokenLifetime, boolean emailVerificationEnabled,
        @NotBlank String termsVersion, @Min(12) int passwordMinCharacters,
        @Min(12) int passwordMaxUtf8Bytes, boolean secureCookie,
        @Min(1) int loginRateLimit, @Min(1) int recoveryRateLimit, @NotNull Duration rateLimitWindow) {}
