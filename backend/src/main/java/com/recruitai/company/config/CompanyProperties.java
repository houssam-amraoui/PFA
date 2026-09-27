package com.recruitai.company.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("recruitai.company")
public record CompanyProperties(@NotNull Duration invitationLifetime) {}
