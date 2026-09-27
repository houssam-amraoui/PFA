package com.recruitai.application.repository;

import com.recruitai.application.entity.JobApplication;
import jakarta.persistence.LockModeType;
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

public interface JobApplicationRepository extends JpaRepository<JobApplication, UUID> {
    interface StatusCount {
        String getStatus();
        long getTotal();
    }
    Optional<JobApplication> findByIdAndCandidateProfileId(UUID id, UUID candidateProfileId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select application from JobApplication application where application.id = :id and application.candidateProfileId = :profileId")
    Optional<JobApplication> lockByIdAndCandidateProfileId(@Param("id") UUID id,
            @Param("profileId") UUID candidateProfileId);

    boolean existsByCandidateProfileIdAndJobIdAndCurrentStatusIn(
            UUID candidateProfileId, UUID jobId, Set<com.recruitai.application.api.ApplicationStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select application from JobApplication application where application.id = :id")
    Optional<JobApplication> lockById(@Param("id") UUID id);

    @Query(value = """
            SELECT a.id
              FROM job_applications a
              JOIN jobs j ON j.id = a.job_id
              JOIN companies c ON c.id = j.company_id
             WHERE a.candidate_profile_id = :profileId
               AND (:statusesEmpty OR a.current_status IN (:statuses))
               AND (:jobId IS NULL OR a.job_id = :jobId)
               AND (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(c.name) LIKE :q ESCAPE '\\')
             ORDER BY
               CASE WHEN :sortField = 'submittedAt' AND :sortDirection = 'asc' THEN a.submitted_at END ASC NULLS LAST,
               CASE WHEN :sortField = 'submittedAt' AND :sortDirection = 'desc' THEN a.submitted_at END DESC NULLS LAST,
               CASE WHEN :sortField = 'updatedAt' AND :sortDirection = 'asc' THEN a.updated_at END ASC NULLS LAST,
               CASE WHEN :sortField = 'updatedAt' AND :sortDirection = 'desc' THEN a.updated_at END DESC NULLS LAST,
               CASE WHEN :sortField = 'currentStatus' AND :sortDirection = 'asc' THEN a.current_status END ASC NULLS LAST,
               CASE WHEN :sortField = 'currentStatus' AND :sortDirection = 'desc' THEN a.current_status END DESC NULLS LAST,
               a.id ASC
            """,
            countQuery = """
            SELECT count(*)
              FROM job_applications a
              JOIN jobs j ON j.id = a.job_id
              JOIN companies c ON c.id = j.company_id
             WHERE a.candidate_profile_id = :profileId
               AND (:statusesEmpty OR a.current_status IN (:statuses))
               AND (:jobId IS NULL OR a.job_id = :jobId)
               AND (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(c.name) LIKE :q ESCAPE '\\')
            """, nativeQuery = true)
    Page<UUID> findCandidateIds(@Param("profileId") UUID profileId,
            @Param("statusesEmpty") boolean statusesEmpty, @Param("statuses") Set<String> statuses,
            @Param("jobId") UUID jobId, @Param("q") String q,
            @Param("sortField") String sortField, @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query(value = """
            SELECT a.id
              FROM job_applications a
              JOIN jobs j ON j.id = a.job_id
              JOIN candidate_profiles cp ON cp.id = a.candidate_profile_id
              JOIN users u ON u.id = cp.user_id
             WHERE j.company_id = :companyId
               AND (:statusesEmpty OR a.current_status IN (:statuses))
               AND (:jobId IS NULL OR a.job_id = :jobId)
               AND (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(concat(u.first_name, ' ', u.last_name)) LIKE :q ESCAPE '\\')
             ORDER BY
               CASE WHEN :sortField = 'submittedAt' AND :sortDirection = 'asc' THEN a.submitted_at END ASC NULLS LAST,
               CASE WHEN :sortField = 'submittedAt' AND :sortDirection = 'desc' THEN a.submitted_at END DESC NULLS LAST,
               CASE WHEN :sortField = 'updatedAt' AND :sortDirection = 'asc' THEN a.updated_at END ASC NULLS LAST,
               CASE WHEN :sortField = 'updatedAt' AND :sortDirection = 'desc' THEN a.updated_at END DESC NULLS LAST,
               CASE WHEN :sortField = 'currentStatus' AND :sortDirection = 'asc' THEN a.current_status END ASC NULLS LAST,
               CASE WHEN :sortField = 'currentStatus' AND :sortDirection = 'desc' THEN a.current_status END DESC NULLS LAST,
               a.id ASC
            """,
            countQuery = """
            SELECT count(*)
              FROM job_applications a
              JOIN jobs j ON j.id = a.job_id
              JOIN candidate_profiles cp ON cp.id = a.candidate_profile_id
              JOIN users u ON u.id = cp.user_id
             WHERE j.company_id = :companyId
               AND (:statusesEmpty OR a.current_status IN (:statuses))
               AND (:jobId IS NULL OR a.job_id = :jobId)
               AND (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(concat(u.first_name, ' ', u.last_name)) LIKE :q ESCAPE '\\')
            """, nativeQuery = true)
    Page<UUID> findCompanyIds(@Param("companyId") UUID companyId,
            @Param("statusesEmpty") boolean statusesEmpty, @Param("statuses") Set<String> statuses,
            @Param("jobId") UUID jobId, @Param("q") String q,
            @Param("sortField") String sortField, @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query("select application from JobApplication application where application.id in :ids")
    List<JobApplication> findAllByIds(@Param("ids") List<UUID> ids);

    @Query(value = "select current_status as status, count(*) as total from job_applications " +
            "where candidate_profile_id = :profileId group by current_status", nativeQuery = true)
    List<StatusCount> countByCandidateAndStatus(@Param("profileId") UUID profileId);

    @Query(value = "select application.current_status as status, count(*) as total " +
            "from job_applications application join jobs job on job.id = application.job_id " +
            "where job.company_id = :companyId group by application.current_status", nativeQuery = true)
    List<StatusCount> countByCompanyAndStatus(@Param("companyId") UUID companyId);

    @Query(value = "select current_status as status, count(*) as total from job_applications group by current_status",
            nativeQuery = true)
    List<StatusCount> countByStatus();
}
