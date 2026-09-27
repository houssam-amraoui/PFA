package com.recruitai.ai.service;

import com.recruitai.ai.api.AiEmbeddingProvider;
import com.recruitai.ai.api.AiEmbeddingResponse;
import com.recruitai.ai.api.AiEmbeddingTarget;
import com.recruitai.ai.api.AiProviderException;
import com.recruitai.ai.api.AiProviderIdentity;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Objects;
import org.springframework.ai.embedding.EmbeddingModel;

/** Provider-neutral embedding adapter with strict response validation. */
public final class SpringAiEmbeddingProvider implements AiEmbeddingProvider {
    private final EmbeddingModel model;
    private final AiProviderIdentity identity;
    private final String modelRevision;
    private final int dimensions;

    public SpringAiEmbeddingProvider(EmbeddingModel model, AiProviderIdentity identity,
            String modelRevision, int dimensions) {
        this.model = Objects.requireNonNull(model);
        this.identity = Objects.requireNonNull(identity);
        this.modelRevision = requireText(modelRevision);
        if (dimensions <= 0) throw new IllegalArgumentException("dimensions must be positive");
        this.dimensions = dimensions;
    }

    @Override
    public AiEmbeddingTarget target() {
        return new AiEmbeddingTarget(identity, modelRevision, dimensions);
    }

    @Override
    public AiEmbeddingResponse embed(String input) {
        if (input == null || input.isBlank()) throw new IllegalArgumentException("Embedding input cannot be blank");
        try {
            float[] vector = model.embed(input);
            validate(vector);
            return new AiEmbeddingResponse(vector, identity, modelRevision, dimensions);
        } catch (AiProviderException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new AiProviderException(timeout(exception) ? "PROVIDER_TIMEOUT" : "PROVIDER_UNAVAILABLE", true);
        }
    }

    private void validate(float[] vector) {
        if (vector == null || vector.length != dimensions) throw new AiProviderException("INVALID_EMBEDDING", false);
        double norm = 0;
        for (float value : vector) {
            if (!Float.isFinite(value)) throw new AiProviderException("INVALID_EMBEDDING", false);
            norm += (double) value * value;
        }
        if (norm == 0) throw new AiProviderException("INVALID_EMBEDDING", false);
    }

    private static String requireText(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("modelRevision cannot be blank");
        return value;
    }

    private static boolean timeout(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException
                    || cause instanceof java.util.concurrent.TimeoutException) return true;
        }
        return false;
    }
}
