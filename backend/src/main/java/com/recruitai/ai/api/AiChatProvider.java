package com.recruitai.ai.api;

public interface AiChatProvider {
    AiChatResponse complete(AiChatRequest request);
}
