package com.recruitai.ai;

import com.recruitai.ai.api.AiChatRequest;
import com.recruitai.ai.api.AiProviderIdentity;
import com.recruitai.ai.api.AiProviderException;
import java.net.SocketTimeoutException;
import com.recruitai.ai.service.SpringAiChatProvider;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SpringAiChatProviderTest {
    @Test
    void delegatesThroughSpringAiAndKeepsConfiguredIdentity() {
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(
                new Generation(new AssistantMessage("{\"headline\":\"Engineer\"}")))));
        var identity = new AiProviderIdentity("openai-compatible", "local-model");
        var provider = new SpringAiChatProvider(model, identity);

        var response = provider.complete(new AiChatRequest("Return JSON", "CV text"));

        assertThat(response.content()).isEqualTo("{\"headline\":\"Engineer\"}");
        assertThat(response.identity()).isEqualTo(identity);
        assertThat(response.toString()).doesNotContain("Engineer");
        verify(model).call(any(Prompt.class));
    }

    @Test
    void translatesProviderDetailsIntoSafeTimeoutFailure() {
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenThrow(new RuntimeException(
                "secret provider diagnostic", new SocketTimeoutException("upstream host")));
        var provider = new SpringAiChatProvider(model, new AiProviderIdentity("openai", "model"));

        assertThatThrownBy(() -> provider.complete(new AiChatRequest("system", "private CV")))
                .isInstanceOf(AiProviderException.class)
                .satisfies(error -> {
                    AiProviderException failure = (AiProviderException) error;
                    assertThat(failure.code()).isEqualTo("PROVIDER_TIMEOUT");
                    assertThat(failure.retryable()).isTrue();
                    assertThat(failure).hasMessage("AI provider request failed");
                    assertThat(failure.getMessage()).doesNotContain("secret", "private CV");
                });
    }
}
