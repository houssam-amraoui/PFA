package com.recruitai.common;

import com.recruitai.common.config.VectorProperties;
import com.recruitai.common.security.SecurityProperties;
import jakarta.validation.Validation;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigurationTest {
    @Test
    void vectorDimensionsAreConfigurableAndPositive() {
        new ApplicationContextRunner().withUserConfiguration(PropertiesConfiguration.class)
                .withPropertyValues("recruitai.vector.dimensions=768")
                .run(context -> assertThat(context.getBean(VectorProperties.class).dimensions()).isEqualTo(768));
        new ApplicationContextRunner().withUserConfiguration(PropertiesConfiguration.class)
                .withPropertyValues("recruitai.vector.dimensions=0")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void wildcardAndNonOriginCorsValuesFailValidation() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            for (String origin : List.of("*", "https://*.example", "https://example/path", "ftp://example", "https://user@example")) {
                assertThat(validator.validate(new SecurityProperties(List.of(origin), true))).isNotEmpty();
            }
            assertThat(validator.validate(new SecurityProperties(List.of("https://example", "http://localhost:5173"), true))).isEmpty();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(VectorProperties.class)
    static class PropertiesConfiguration {}
}
