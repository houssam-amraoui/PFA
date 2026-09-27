package com.recruitai.cv.repository;

import com.recruitai.cv.entity.CvAnalysis;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.recruitai.cv.entity.CvAnalysisStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import org.springframework.data.domain.Pageable;

public interface CvAnalysisRepository extends JpaRepository<CvAnalysis, UUID> {
    Optional<CvAnalysis> findByIdAndCvDocumentId(UUID id, UUID cvDocumentId);
    Optional<CvAnalysis> findFirstByCvDocumentIdOrderByAttemptNumberDesc(UUID cvDocumentId);
    List<CvAnalysis> findByCvDocumentIdOrderByAttemptNumberDesc(UUID cvDocumentId);
    Optional<CvAnalysis> findFirstByCvDocumentIdAndStatusOrderByAttemptNumberDesc(
            UUID cvDocumentId, CvAnalysisStatus status);
    boolean existsByCvDocumentIdAndStatusIn(UUID cvDocumentId, List<CvAnalysisStatus> statuses);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select analysis from CvAnalysis analysis where analysis.id = :id")
    Optional<CvAnalysis> lockById(@Param("id") UUID id);
    @Query(value = """
            SELECT analysis.id
              FROM cv_analyses analysis
              JOIN cv_documents document ON document.id = analysis.cv_document_id
             WHERE document.deletion_pending_at IS NULL
               AND (analysis.status = 'PENDING'
                    OR (analysis.status = 'PROCESSING' AND analysis.lease_expires_at <= :now))
             ORDER BY coalesce(analysis.lease_expires_at, analysis.created_at), analysis.id
            """, nativeQuery = true)
    List<UUID> findRecoverableIds(@Param("now") Instant now, Pageable pageable);

    @Query(value = """
            SELECT count(*)
              FROM cv_documents document
              JOIN LATERAL (
                    SELECT analysis.status
                      FROM cv_analyses analysis
                     WHERE analysis.cv_document_id = document.id
                     ORDER BY analysis.attempt_number DESC
                     LIMIT 1
              ) latest ON true
             WHERE document.candidate_profile_id = :profileId
               AND document.deletion_pending_at IS NULL
               AND latest.status = :status
            """, nativeQuery = true)
    long countLatestStatus(@Param("profileId") UUID profileId, @Param("status") String status);
}
