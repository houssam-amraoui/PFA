package com.recruitai.matching.repository;

import com.recruitai.matching.entity.JobEmbedding;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobEmbeddingRepository extends JpaRepository<JobEmbedding, UUID> {
    Optional<JobEmbedding> findByJobId(UUID jobId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select embedding from JobEmbedding embedding where embedding.id = :id")
    Optional<JobEmbedding> lockById(@Param("id") UUID id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select embedding from JobEmbedding embedding where embedding.jobId = :jobId")
    Optional<JobEmbedding> lockByJobId(@Param("jobId") UUID jobId);
}
