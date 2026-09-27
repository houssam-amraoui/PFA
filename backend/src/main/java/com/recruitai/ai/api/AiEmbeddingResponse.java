package com.recruitai.ai.api;

import java.util.Arrays;
import java.util.Objects;

public record AiEmbeddingResponse(float[] vector, AiProviderIdentity identity,
        String modelRevision, int dimensions) {
    public AiEmbeddingResponse {
        vector = Arrays.copyOf(Objects.requireNonNull(vector), vector.length);
        identity = Objects.requireNonNull(identity);
        if (modelRevision == null || modelRevision.isBlank())
            throw new IllegalArgumentException("modelRevision cannot be blank");
        if (dimensions <= 0 || vector.length != dimensions)
            throw new IllegalArgumentException("Embedding dimensions are invalid");
    }

    @Override public float[] vector() { return Arrays.copyOf(vector, vector.length); }
}
