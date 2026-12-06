package com.recruitai.ai.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("recruitai.ai.provider-settings")
public class AiProviderProperties {
    public enum Provider { OPENAI, LM_STUDIO }

    @NotNull private Provider provider = Provider.LM_STUDIO;
    @NotBlank private String baseUrl = "http://localhost:1234";
    @NotBlank private String apiKey = "lm-studio";
    @NotBlank private String chatModel = "local-model";
    @NotNull private Duration timeout = Duration.ofSeconds(60);
    @Min(1) @Max(3) private int maxAttempts = 2;

    public Provider getProvider() { return provider; }
    public void setProvider(Provider provider) { this.provider = provider; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) {
        if (baseUrl != null) {
            URI uri = URI.create(baseUrl);
            if (!uri.isAbsolute() || !("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))) {
                throw new IllegalArgumentException("AI base URL must be an absolute HTTP(S) URL");
            }
        }
        this.baseUrl = baseUrl;
    }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getChatModel() { return chatModel; }
    public void setChatModel(String chatModel) { this.chatModel = chatModel; }
    public Duration getTimeout() { return timeout; }
    public void setTimeout(Duration timeout) { this.timeout = timeout; }
    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }

    public String providerId() {
        return provider == Provider.OPENAI ? "openai" : "lm-studio";
    }
}
