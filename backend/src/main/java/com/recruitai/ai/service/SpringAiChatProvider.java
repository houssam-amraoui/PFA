package com.recruitai.ai.service;

import com.recruitai.ai.api.AiChatProvider;
import com.recruitai.ai.api.AiChatRequest;
import com.recruitai.ai.api.AiChatResponse;
import com.recruitai.ai.api.AiProviderIdentity;
import com.recruitai.ai.api.AiProviderException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;

/** Provider-neutral adapter. Provider-specific beans and environment settings are configured separately. */
public final class SpringAiChatProvider implements AiChatProvider {
    private final ChatModel chatModel;
    private final AiProviderIdentity identity;

    public SpringAiChatProvider(ChatModel chatModel, AiProviderIdentity identity) {
        this.chatModel = Objects.requireNonNull(chatModel);
        this.identity = Objects.requireNonNull(identity);
    }

    @Override
    public AiChatResponse complete(AiChatRequest request) {
        try {
            var response = chatModel.call(new Prompt(List.of(
                    new SystemMessage(request.systemPrompt()), new UserMessage(request.userPrompt()))));
            if (response == null || response.getResult() == null
                    || response.getResult().getOutput() == null
                    || response.getResult().getOutput().getText() == null
                    || response.getResult().getOutput().getText().isBlank()) {
                throw new AiProviderException("PROVIDER_UNAVAILABLE", true);
            }
            return new AiChatResponse(response.getResult().getOutput().getText(), identity);
        } catch (AiProviderException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new AiProviderException(timeout(exception) ? "PROVIDER_TIMEOUT" : "PROVIDER_UNAVAILABLE", true);
        }
    }

    private static boolean timeout(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException
                    || cause instanceof java.util.concurrent.TimeoutException) return true;
        }
        return false;
    }
}
