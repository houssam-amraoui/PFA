package com.recruitai.ai.api;

import java.util.Objects;

public record AiEmbeddingTarget(AiProviderIdentity identity, String modelRevision, int dimensions) {
    public AiEmbeddingTarget {
        identity = Objects.requireNonNull(identity);
        if (modelRevision == null || modelRevision.isBlank())
            throw new IllegalArgumentException("modelRevision cannot be blank");
        if (dimensions <= 0) throw new IllegalArgumentException("dimensions must be positive");
    }
}
