package com.recruitai.ai.api;

import java.util.Objects;

public record AiChatResponse(String content, AiProviderIdentity identity) {
    public AiChatResponse {
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(identity, "identity");
    }

    @Override
    public String toString() {
        return "AiChatResponse[content=<redacted>, identity=" + identity + "]";
    }
}
