package com.recruitai.ai;

import com.recruitai.ai.api.AiProviderException;
import com.recruitai.ai.api.AiProviderIdentity;
import com.recruitai.ai.service.SpringAiEmbeddingProvider;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SpringAiEmbeddingProviderTest {
    @Test
    void returnsConfiguredIdentityAndValidatedVector() {
        EmbeddingModel model = mock(EmbeddingModel.class);
        when(model.embed("profile")).thenReturn(new float[]{1, 2, 3});
        var provider = new SpringAiEmbeddingProvider(model,
                new AiProviderIdentity("openai", "text-embedding"), "configured", 3);

        var response = provider.embed("profile");

        assertThat(response.vector()).containsExactly(1, 2, 3);
        assertThat(response.dimensions()).isEqualTo(3);
        assertThat(provider.target().identity().model()).isEqualTo("text-embedding");
    }

    @Test
    void rejectsWrongDimensionNonFiniteAndZeroVectorsSafely() {
        EmbeddingModel model = mock(EmbeddingModel.class);
        var provider = new SpringAiEmbeddingProvider(model,
                new AiProviderIdentity("lm-studio", "local"), "configured", 2);
        when(model.embed("wrong")).thenReturn(new float[]{1});
        when(model.embed("nan")).thenReturn(new float[]{Float.NaN, 1});
        when(model.embed("zero")).thenReturn(new float[]{0, 0});

        assertThatThrownBy(() -> provider.embed("wrong")).isInstanceOf(AiProviderException.class)
                .extracting("code").isEqualTo("INVALID_EMBEDDING");
        assertThatThrownBy(() -> provider.embed("nan")).isInstanceOf(AiProviderException.class)
                .extracting("code").isEqualTo("INVALID_EMBEDDING");
        assertThatThrownBy(() -> provider.embed("zero")).isInstanceOf(AiProviderException.class)
                .extracting("code").isEqualTo("INVALID_EMBEDDING");
    }
}
