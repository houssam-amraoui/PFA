package com.recruitai.ai.api;

import java.util.Objects;

public record AiProviderIdentity(String provider, String model) {
    public AiProviderIdentity {
        provider = requireText(provider, "provider");
        model = requireText(model, "model");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " cannot be blank");
        return value;
    }
}
