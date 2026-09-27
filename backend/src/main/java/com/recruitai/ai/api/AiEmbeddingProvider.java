package com.recruitai.ai.api;

public interface AiEmbeddingProvider {
    AiEmbeddingTarget target();
    AiEmbeddingResponse embed(String input);
}
