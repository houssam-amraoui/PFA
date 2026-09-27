package com.recruitai.matching.repository;

import com.recruitai.matching.entity.CandidateEmbedding;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CandidateEmbeddingRepository extends JpaRepository<CandidateEmbedding, UUID> {
    Optional<CandidateEmbedding> findByCandidateProfileId(UUID profileId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select embedding from CandidateEmbedding embedding where embedding.id = :id")
    Optional<CandidateEmbedding> lockById(@Param("id") UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select embedding from CandidateEmbedding embedding where embedding.candidateProfileId = :profileId")
    Optional<CandidateEmbedding> lockByProfileId(@Param("profileId") UUID profileId);
}
