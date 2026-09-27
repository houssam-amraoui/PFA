package com.recruitai.matching.repository;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class SemanticSimilarityRepository {
    private final EntityManager entityManager;

    public SemanticSimilarityRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public OptionalDouble findCompatibleCosineSimilarity(UUID candidateProfileId, UUID jobId) {
        @SuppressWarnings("unchecked")
        List<Number> values = entityManager.createNativeQuery("""
                with compatible as materialized (
                  select candidate.embedding as candidate_vector, job.embedding as job_vector
                  from candidate_embeddings candidate
                  join job_embeddings job
                    on job.provider = candidate.provider
                   and job.model = candidate.model
                   and job.model_revision = candidate.model_revision
                   and job.dimensions = candidate.dimensions
                  where candidate.candidate_profile_id = :candidateProfileId
                    and job.job_id = :jobId
                    and candidate.status = 'READY'
                    and job.status = 'READY'
                    and candidate.embedding is not null
                    and job.embedding is not null
                    and vector_dims(candidate.embedding) = candidate.dimensions
                    and vector_dims(job.embedding) = job.dimensions
                )
                select 1 - (candidate_vector <=> job_vector) from compatible
                """).setParameter("candidateProfileId", candidateProfileId)
                .setParameter("jobId", jobId)
                .getResultList();
        return values.isEmpty() ? OptionalDouble.empty() : OptionalDouble.of(values.getFirst().doubleValue());
    }

    public Optional<EmbeddingIdentity> findCompatibleIdentity(UUID candidateProfileId, UUID jobId) {
        @SuppressWarnings("unchecked")
        List<Object[]> values = entityManager.createNativeQuery("""
                select candidate.provider, candidate.model, candidate.model_revision, candidate.dimensions
                  from candidate_embeddings candidate
                  join job_embeddings job on job.job_id = :jobId
                 where candidate.candidate_profile_id = :candidateProfileId
                   and candidate.status = 'READY' and job.status = 'READY'
                   and candidate.provider = job.provider and candidate.model = job.model
                   and candidate.model_revision = job.model_revision and candidate.dimensions = job.dimensions
                """).setParameter("candidateProfileId", candidateProfileId).setParameter("jobId", jobId)
                .getResultList();
        if (values.isEmpty()) return Optional.empty();
        Object[] row = values.getFirst();
        return Optional.of(new EmbeddingIdentity((String) row[0], (String) row[1], (String) row[2],
                ((Number) row[3]).intValue()));
    }

    public record EmbeddingIdentity(String provider, String model, String modelRevision, int dimensions) {}
}
