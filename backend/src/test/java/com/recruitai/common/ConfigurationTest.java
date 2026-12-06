package com.recruitai.common;

import com.recruitai.common.security.SecurityProperties;
import jakarta.validation.Validation;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigurationTest {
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
}
