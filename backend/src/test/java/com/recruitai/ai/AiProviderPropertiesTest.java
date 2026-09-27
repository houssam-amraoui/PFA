package com.recruitai.ai;

import com.recruitai.ai.config.AiProviderProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class AiProviderPropertiesTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(PropertiesConfiguration.class);

    @Test
    void bindsOpenAiCompatibleProviderSettings() {
        context.withPropertyValues(
                "recruitai.ai.provider-settings.provider=LM_STUDIO",
                "recruitai.ai.provider-settings.base-url=http://localhost:1234/v1",
                "recruitai.ai.provider-settings.api-key=local-key",
                "recruitai.ai.provider-settings.chat-model=qwen",
                "recruitai.ai.provider-settings.embedding-model=text-embedding",
                "recruitai.ai.provider-settings.embedding-dimensions=768",
                "recruitai.ai.provider-settings.timeout=30s",
                "recruitai.ai.provider-settings.max-attempts=2")
                .run(application -> {
                    AiProviderProperties properties = application.getBean(AiProviderProperties.class);
                    assertThat(properties.providerId()).isEqualTo("lm-studio");
                    assertThat(properties.getBaseUrl()).isEqualTo("http://localhost:1234/v1");
                    assertThat(properties.getChatModel()).isEqualTo("qwen");
                    assertThat(properties.getEmbeddingDimensions()).isEqualTo(768);
                    assertThat(properties.getTimeout()).hasSeconds(30);
                });
    }

    @Test
    void rejectsInvalidUrlDimensionsAndRetryCount() {
        context.withPropertyValues("recruitai.ai.provider-settings.base-url=file:/tmp/model")
                .run(application -> assertThat(application).hasFailed());
        context.withPropertyValues("recruitai.ai.provider-settings.embedding-dimensions=0")
                .run(application -> assertThat(application).hasFailed());
        context.withPropertyValues("recruitai.ai.provider-settings.max-attempts=4")
                .run(application -> assertThat(application).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AiProviderProperties.class)
    static class PropertiesConfiguration {}
}
