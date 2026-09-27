package com.recruitai.cv.repository;

import com.recruitai.cv.entity.CvDocument;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CvDocumentRepository extends JpaRepository<CvDocument, UUID> {
    Page<CvDocument> findByCandidateProfileIdAndDeletionPendingAtIsNull(UUID profileId, Pageable pageable);
    Page<CvDocument> findByCandidateProfileIdAndDeletionPendingAtIsNullAndPrimary(UUID profileId,
                                                                                  boolean primary,
                                                                                  Pageable pageable);
    Optional<CvDocument> findByIdAndCandidateProfileId(UUID id, UUID profileId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cv from CvDocument cv where cv.id = :id")
    Optional<CvDocument> lockById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select cv from CvDocument cv where cv.id = :id and cv.candidateProfileId = :profileId")
    Optional<CvDocument> lockOwned(@Param("id") UUID id, @Param("profileId") UUID profileId);

    @Modifying(flushAutomatically = true)
    @Query("update CvDocument cv set cv.primary = false where cv.candidateProfileId = :profileId " +
           "and cv.primary = true and cv.id <> :selectedId")
    int clearOtherPrimary(@Param("profileId") UUID profileId, @Param("selectedId") UUID selectedId);
}
