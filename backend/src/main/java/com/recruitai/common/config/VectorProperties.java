package com.recruitai.common.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Generation settings only; no embedding provider or business tables yet. */
@Validated
@ConfigurationProperties("recruitai.vector")
public record VectorProperties(@Min(1) int dimensions) {}
