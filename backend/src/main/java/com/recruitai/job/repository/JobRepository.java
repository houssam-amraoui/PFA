package com.recruitai.job.repository;

import com.recruitai.job.entity.Job;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobRepository extends JpaRepository<Job, UUID> {
    interface StatusCount {
        String getStatus();
        long getTotal();
    }
    Page<Job> findByStatusOrderByIdAsc(com.recruitai.job.api.JobStatus status, Pageable pageable);
    @Query("select j.companyId from Job j where j.id = :id")
    Optional<UUID> findCompanyIdById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select j from Job j where j.id = :id")
    Optional<Job> lockById(@Param("id") UUID id);

    @Query(value = """
            SELECT j.id
              FROM jobs j
              JOIN companies c ON c.id = j.company_id
             WHERE j.status = 'PUBLISHED'
               AND c.verification_status = 'VERIFIED'
               AND j.application_deadline > :now
               AND (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(coalesce(j.description, '')) LIKE :q ESCAPE '\\'
                    OR lower(c.name) LIKE :q ESCAPE '\\')
               AND (:workModesEmpty OR j.work_mode IN (:workModes))
               AND (:contractTypesEmpty OR j.contract_type IN (:contractTypes))
               AND (:city IS NULL OR lower(j.city) = :city)
               AND (:country IS NULL OR lower(j.country) = :country)
               AND (:companyId IS NULL OR j.company_id = :companyId)
               AND (:minExperience IS NULL OR j.minimum_experience_years >= :minExperience)
               AND (:maxExperience IS NULL OR j.minimum_experience_years <= :maxExperience)
               AND (:educationLevelsEmpty OR j.education_level IN (:educationLevels))
               AND (:skillsEmpty OR EXISTS (
                    SELECT 1 FROM job_skills js JOIN skills s ON s.id = js.skill_id
                     WHERE js.job_id = j.id AND s.normalized_name IN (:skills)))
             ORDER BY
               CASE WHEN :sortField = 'publishedAt' AND :sortDirection = 'asc' THEN j.published_at END ASC NULLS LAST,
               CASE WHEN :sortField = 'publishedAt' AND :sortDirection = 'desc' THEN j.published_at END DESC NULLS LAST,
               CASE WHEN :sortField = 'title' AND :sortDirection = 'asc' THEN lower(j.title) END ASC NULLS LAST,
               CASE WHEN :sortField = 'title' AND :sortDirection = 'desc' THEN lower(j.title) END DESC NULLS LAST,
               CASE WHEN :sortField = 'applicationDeadline' AND :sortDirection = 'asc' THEN j.application_deadline END ASC NULLS LAST,
               CASE WHEN :sortField = 'applicationDeadline' AND :sortDirection = 'desc' THEN j.application_deadline END DESC NULLS LAST,
               j.id ASC
            """,
            countQuery = """
            SELECT count(*)
              FROM jobs j
              JOIN companies c ON c.id = j.company_id
             WHERE j.status = 'PUBLISHED'
               AND c.verification_status = 'VERIFIED'
               AND j.application_deadline > :now
               AND (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(coalesce(j.description, '')) LIKE :q ESCAPE '\\'
                    OR lower(c.name) LIKE :q ESCAPE '\\')
               AND (:workModesEmpty OR j.work_mode IN (:workModes))
               AND (:contractTypesEmpty OR j.contract_type IN (:contractTypes))
               AND (:city IS NULL OR lower(j.city) = :city)
               AND (:country IS NULL OR lower(j.country) = :country)
               AND (:companyId IS NULL OR j.company_id = :companyId)
               AND (:minExperience IS NULL OR j.minimum_experience_years >= :minExperience)
               AND (:maxExperience IS NULL OR j.minimum_experience_years <= :maxExperience)
               AND (:educationLevelsEmpty OR j.education_level IN (:educationLevels))
               AND (:skillsEmpty OR EXISTS (
                    SELECT 1 FROM job_skills js JOIN skills s ON s.id = js.skill_id
                     WHERE js.job_id = j.id AND s.normalized_name IN (:skills)))
            """, nativeQuery = true)
    Page<UUID> findPublicIds(@Param("now") Instant now, @Param("q") String q,
            @Param("workModesEmpty") boolean workModesEmpty,
            @Param("workModes") Set<String> workModes,
            @Param("contractTypesEmpty") boolean contractTypesEmpty,
            @Param("contractTypes") Set<String> contractTypes,
            @Param("city") String city, @Param("country") String country,
            @Param("companyId") UUID companyId,
            @Param("minExperience") BigDecimal minExperience,
            @Param("maxExperience") BigDecimal maxExperience,
            @Param("educationLevelsEmpty") boolean educationLevelsEmpty,
            @Param("educationLevels") Set<String> educationLevels,
            @Param("skillsEmpty") boolean skillsEmpty, @Param("skills") Set<String> skills,
            @Param("sortField") String sortField, @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query(value = """
            SELECT j.id
              FROM jobs j
             WHERE j.company_id = :companyId
               AND (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(coalesce(j.description, '')) LIKE :q ESCAPE '\\')
               AND (:statusesEmpty OR j.status IN (:statuses))
               AND (:workModesEmpty OR j.work_mode IN (:workModes))
               AND (:contractTypesEmpty OR j.contract_type IN (:contractTypes))
             ORDER BY
               CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'asc' THEN j.created_at END ASC NULLS LAST,
               CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'desc' THEN j.created_at END DESC NULLS LAST,
               CASE WHEN :sortField = 'title' AND :sortDirection = 'asc' THEN lower(j.title) END ASC NULLS LAST,
               CASE WHEN :sortField = 'title' AND :sortDirection = 'desc' THEN lower(j.title) END DESC NULLS LAST,
               CASE WHEN :sortField = 'applicationDeadline' AND :sortDirection = 'asc' THEN j.application_deadline END ASC NULLS LAST,
               CASE WHEN :sortField = 'applicationDeadline' AND :sortDirection = 'desc' THEN j.application_deadline END DESC NULLS LAST,
               CASE WHEN :sortField = 'status' AND :sortDirection = 'asc' THEN j.status END ASC NULLS LAST,
               CASE WHEN :sortField = 'status' AND :sortDirection = 'desc' THEN j.status END DESC NULLS LAST,
               j.id ASC
            """,
            countQuery = """
            SELECT count(*) FROM jobs j
             WHERE j.company_id = :companyId
               AND (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(coalesce(j.description, '')) LIKE :q ESCAPE '\\')
               AND (:statusesEmpty OR j.status IN (:statuses))
               AND (:workModesEmpty OR j.work_mode IN (:workModes))
               AND (:contractTypesEmpty OR j.contract_type IN (:contractTypes))
            """, nativeQuery = true)
    Page<UUID> findCompanyIds(@Param("companyId") UUID companyId, @Param("q") String q,
            @Param("statusesEmpty") boolean statusesEmpty, @Param("statuses") Set<String> statuses,
            @Param("workModesEmpty") boolean workModesEmpty, @Param("workModes") Set<String> workModes,
            @Param("contractTypesEmpty") boolean contractTypesEmpty,
            @Param("contractTypes") Set<String> contractTypes,
            @Param("sortField") String sortField, @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query(value = """
            SELECT j.id
              FROM jobs j
              JOIN companies c ON c.id = j.company_id
             WHERE (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(c.name) LIKE :q ESCAPE '\\')
               AND (:statusesEmpty OR j.status IN (:statuses))
               AND (:companyId IS NULL OR j.company_id = :companyId)
               AND (:verificationStatusesEmpty OR c.verification_status IN (:verificationStatuses))
             ORDER BY
               CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'asc' THEN j.created_at END ASC,
               CASE WHEN :sortField = 'createdAt' AND :sortDirection = 'desc' THEN j.created_at END DESC,
               CASE WHEN :sortField = 'title' AND :sortDirection = 'asc' THEN lower(j.title) END ASC,
               CASE WHEN :sortField = 'title' AND :sortDirection = 'desc' THEN lower(j.title) END DESC,
               CASE WHEN :sortField = 'status' AND :sortDirection = 'asc' THEN j.status END ASC,
               CASE WHEN :sortField = 'status' AND :sortDirection = 'desc' THEN j.status END DESC,
               j.id ASC
            """,
            countQuery = """
            SELECT count(*)
              FROM jobs j
              JOIN companies c ON c.id = j.company_id
             WHERE (:q IS NULL OR lower(j.title) LIKE :q ESCAPE '\\'
                    OR lower(c.name) LIKE :q ESCAPE '\\')
               AND (:statusesEmpty OR j.status IN (:statuses))
               AND (:companyId IS NULL OR j.company_id = :companyId)
               AND (:verificationStatusesEmpty OR c.verification_status IN (:verificationStatuses))
            """, nativeQuery = true)
    Page<UUID> findAdminIds(@Param("q") String q,
            @Param("statusesEmpty") boolean statusesEmpty, @Param("statuses") Set<String> statuses,
            @Param("companyId") UUID companyId,
            @Param("verificationStatusesEmpty") boolean verificationStatusesEmpty,
            @Param("verificationStatuses") Set<String> verificationStatuses,
            @Param("sortField") String sortField, @Param("sortDirection") String sortDirection,
            Pageable pageable);

    @Query(value = "select status, count(*) as total from jobs where company_id = :companyId group by status",
            nativeQuery = true)
    java.util.List<StatusCount> countByCompanyAndStatus(@Param("companyId") UUID companyId);

    @Query(value = "select status, count(*) as total from jobs group by status", nativeQuery = true)
    java.util.List<StatusCount> countByStatus();

    interface CompanyCount { UUID getCompanyId(); long getTotal(); }
    @Query("select j.companyId as companyId, count(j) as total from Job j " +
            "where j.companyId in :companyIds group by j.companyId")
    java.util.List<CompanyCount> countByCompanyIds(@Param("companyIds") Collection<UUID> companyIds);
}
