package com.recruitai.common.security;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import java.net.URI;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("recruitai.security")
public record SecurityProperties(@NotEmpty List<String> allowedOrigins, boolean secureCookies) {
    public SecurityProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }

    @AssertTrue(message = "Allowed origins must be explicit HTTP(S) origins without paths or wildcards")
    public boolean isOriginsValid() {
        return allowedOrigins.stream().allMatch(origin -> {
            try {
                URI uri = URI.create(origin);
                return ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                        && uri.getHost() != null && !origin.contains("*")
                        && uri.getRawUserInfo() == null && uri.getRawQuery() == null
                        && uri.getRawFragment() == null
                        && (uri.getRawPath() == null || uri.getRawPath().isEmpty());
            } catch (IllegalArgumentException exception) {
                return false;
            }
        });
    }
}
