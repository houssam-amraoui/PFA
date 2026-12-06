package com.recruitai.matching.repository;

import com.recruitai.matching.entity.MatchResult;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface MatchResultRepository extends JpaRepository<MatchResult, UUID> {
    Optional<MatchResult> findByCandidateProfileIdAndJobId(UUID candidateProfileId, UUID jobId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select result from MatchResult result where result.candidateProfileId = :candidateProfileId and result.jobId = :jobId")
    Optional<MatchResult> lockByCandidateProfileIdAndJobId(
            @Param("candidateProfileId") UUID candidateProfileId, @Param("jobId") UUID jobId);

    List<MatchResult> findByCandidateProfileIdOrderByTotalScoreDescIdAsc(UUID candidateProfileId);
    List<MatchResult> findByJobIdOrderByTotalScoreDescIdAsc(UUID jobId);
    void deleteByCandidateProfileIdAndSourceAnalysisId(UUID candidateProfileId, UUID sourceAnalysisId);
}
