package com.recruitai.candidate.repository;

import com.recruitai.candidate.entity.CandidateProfile;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CandidateProfileRepository extends JpaRepository<CandidateProfile, UUID> {
    Optional<CandidateProfile> findByUserId(UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select profile from CandidateProfile profile where profile.userId = :userId")
    Optional<CandidateProfile> lockByUserId(@Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select profile from CandidateProfile profile where profile.id = :id")
    Optional<CandidateProfile> lockById(@Param("id") UUID id);
    Page<CandidateProfile> findBySourceAnalysisIdIsNotNullOrderByIdAsc(Pageable pageable);
}
