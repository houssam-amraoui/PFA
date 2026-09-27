package com.recruitai.ai.api;

import java.util.Objects;

public record AiChatRequest(String systemPrompt, String userPrompt) {
    public AiChatRequest {
        systemPrompt = requireText(systemPrompt, "systemPrompt");
        userPrompt = requireText(userPrompt, "userPrompt");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " cannot be blank");
        return value;
    }

    @Override
    public String toString() {
        return "AiChatRequest[systemPrompt=<redacted>, userPrompt=<redacted>]";
    }
}
