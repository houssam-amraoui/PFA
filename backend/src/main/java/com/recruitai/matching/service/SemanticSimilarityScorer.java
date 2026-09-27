package com.recruitai.matching.service;

import com.recruitai.matching.repository.SemanticSimilarityRepository;
import com.recruitai.matching.repository.SemanticSimilarityRepository.EmbeddingIdentity;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SemanticSimilarityScorer {
    private final SemanticSimilarityRepository similarities;

    public SemanticSimilarityScorer(SemanticSimilarityRepository similarities) {
        this.similarities = similarities;
    }

    @Transactional(readOnly = true)
    public Optional<ComponentScore> score(UUID candidateProfileId, UUID jobId) {
        Objects.requireNonNull(candidateProfileId, "candidateProfileId");
        Objects.requireNonNull(jobId, "jobId");
        return similarities.findCompatibleCosineSimilarity(candidateProfileId, jobId).stream()
                .mapToObj(SemanticSimilarityScorer::fromCosineSimilarity)
                .findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<EmbeddingIdentity> identity(UUID candidateProfileId, UUID jobId) {
        return similarities.findCompatibleIdentity(candidateProfileId, jobId);
    }

    static ComponentScore fromCosineSimilarity(double similarity) {
        if (!Double.isFinite(similarity))
            throw new IllegalArgumentException("cosine similarity must be finite");
        double clamped = Math.max(0d, Math.min(1d, similarity));
        return ComponentScore.applicable(BigDecimal.valueOf(clamped).multiply(BigDecimal.valueOf(100)),
                "Compatible embedding cosine similarity was normalized to a 0-100 score.");
    }
}
