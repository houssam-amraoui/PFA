package com.recruitai.interview.repository;

import com.recruitai.interview.entity.Interview;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InterviewRepository extends JpaRepository<Interview, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select interview from Interview interview where interview.id = :id")
    Optional<Interview> lockById(@Param("id") UUID id);

    @Query(value = """
            SELECT i.id FROM interviews i
            JOIN job_applications a ON a.id = i.application_id
            WHERE a.candidate_profile_id = :profileId
              AND (:applicationId IS NULL OR i.application_id = :applicationId)
              AND (:jobId IS NULL OR a.job_id = :jobId)
              AND (:responsesEmpty OR i.candidate_response IN (:responses))
              AND (:fromInstant IS NULL OR i.scheduled_at >= :fromInstant)
              AND (:toInstant IS NULL OR i.scheduled_at < :toInstant)
            ORDER BY
              CASE WHEN :sortField = 'scheduledAt' AND :sortDirection = 'asc' THEN i.scheduled_at END ASC,
              CASE WHEN :sortField = 'scheduledAt' AND :sortDirection = 'desc' THEN i.scheduled_at END DESC,
              CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'asc' THEN i.created_at END ASC,
              CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'desc' THEN i.created_at END DESC,
              i.id ASC
            """, countQuery = """
            SELECT count(*) FROM interviews i
            JOIN job_applications a ON a.id = i.application_id
            WHERE a.candidate_profile_id = :profileId
              AND (:applicationId IS NULL OR i.application_id = :applicationId)
              AND (:jobId IS NULL OR a.job_id = :jobId)
              AND (:responsesEmpty OR i.candidate_response IN (:responses))
              AND (:fromInstant IS NULL OR i.scheduled_at >= :fromInstant)
              AND (:toInstant IS NULL OR i.scheduled_at < :toInstant)
            """, nativeQuery = true)
    Page<String> findCandidateIds(@Param("profileId") UUID profileId,
            @Param("applicationId") UUID applicationId, @Param("jobId") UUID jobId,
            @Param("responsesEmpty") boolean responsesEmpty, @Param("responses") Set<String> responses,
            @Param("fromInstant") Instant from, @Param("toInstant") Instant to,
            @Param("sortField") String sortField, @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query(value = """
            SELECT i.id FROM interviews i
            JOIN job_applications a ON a.id = i.application_id
            JOIN jobs j ON j.id = a.job_id
            WHERE j.company_id = :companyId
              AND (:applicationId IS NULL OR i.application_id = :applicationId)
              AND (:jobId IS NULL OR a.job_id = :jobId)
              AND (:responsesEmpty OR i.candidate_response IN (:responses))
              AND (:fromInstant IS NULL OR i.scheduled_at >= :fromInstant)
              AND (:toInstant IS NULL OR i.scheduled_at < :toInstant)
            ORDER BY
              CASE WHEN :sortField = 'scheduledAt' AND :sortDirection = 'asc' THEN i.scheduled_at END ASC,
              CASE WHEN :sortField = 'scheduledAt' AND :sortDirection = 'desc' THEN i.scheduled_at END DESC,
              CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'asc' THEN i.created_at END ASC,
              CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'desc' THEN i.created_at END DESC,
              i.id ASC
            """, countQuery = """
            SELECT count(*) FROM interviews i
            JOIN job_applications a ON a.id = i.application_id
            JOIN jobs j ON j.id = a.job_id
            WHERE j.company_id = :companyId
              AND (:applicationId IS NULL OR i.application_id = :applicationId)
              AND (:jobId IS NULL OR a.job_id = :jobId)
              AND (:responsesEmpty OR i.candidate_response IN (:responses))
              AND (:fromInstant IS NULL OR i.scheduled_at >= :fromInstant)
              AND (:toInstant IS NULL OR i.scheduled_at < :toInstant)
            """, nativeQuery = true)
    Page<String> findCompanyIds(@Param("companyId") UUID companyId,
            @Param("applicationId") UUID applicationId, @Param("jobId") UUID jobId,
            @Param("responsesEmpty") boolean responsesEmpty, @Param("responses") Set<String> responses,
            @Param("fromInstant") Instant from, @Param("toInstant") Instant to,
            @Param("sortField") String sortField, @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query("select interview from Interview interview where interview.id in :ids")
    List<Interview> findAllByIds(@Param("ids") List<UUID> ids);

    @Query(value = """
            SELECT i.id FROM interviews i
            JOIN job_applications a ON a.id = i.application_id
            WHERE a.candidate_profile_id = :profileId
              AND i.scheduled_at > :asOf
              AND i.candidate_response <> 'DECLINED'
              AND a.current_status NOT IN ('ACCEPTED', 'REJECTED', 'WITHDRAWN')
            ORDER BY i.scheduled_at ASC, i.id ASC
            """, countQuery = """
            SELECT count(*) FROM interviews i
            JOIN job_applications a ON a.id = i.application_id
            WHERE a.candidate_profile_id = :profileId
              AND i.scheduled_at > :asOf
              AND i.candidate_response <> 'DECLINED'
              AND a.current_status NOT IN ('ACCEPTED', 'REJECTED', 'WITHDRAWN')
            """, nativeQuery = true)
    Page<String> findUpcomingCandidateIds(@Param("profileId") UUID profileId,
            @Param("asOf") Instant asOf, Pageable pageable);

    @Query(value = """
            SELECT i.id FROM interviews i
            JOIN job_applications a ON a.id = i.application_id
            JOIN jobs j ON j.id = a.job_id
            WHERE j.company_id = :companyId
              AND i.scheduled_at > :asOf
              AND i.candidate_response <> 'DECLINED'
              AND a.current_status NOT IN ('ACCEPTED', 'REJECTED', 'WITHDRAWN')
            ORDER BY i.scheduled_at ASC, i.id ASC
            """, countQuery = """
            SELECT count(*) FROM interviews i
            JOIN job_applications a ON a.id = i.application_id
            JOIN jobs j ON j.id = a.job_id
            WHERE j.company_id = :companyId
              AND i.scheduled_at > :asOf
              AND i.candidate_response <> 'DECLINED'
              AND a.current_status NOT IN ('ACCEPTED', 'REJECTED', 'WITHDRAWN')
            """, nativeQuery = true)
    Page<String> findUpcomingCompanyIds(@Param("companyId") UUID companyId,
            @Param("asOf") Instant asOf, Pageable pageable);
}
