package com.recruitai.job.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Job-owned aggregate counts for platform administration. */
public interface JobAdministration {
    Counts counts();
    Map<UUID, Long> countsByCompany(Collection<UUID> companyIds);
    Page<JobSummary> search(String q, Set<JobStatus> statuses, UUID companyId,
            Set<String> verificationStatuses, String sort, int page, int size);
    Optional<JobSummary> findById(UUID jobId);
    ModerationResult moderate(UUID jobId, UUID actorId, JobModerationAction action,
            String reason, long expectedVersion);

    record Counts(long total, Map<JobStatus, Long> byStatus) {}
    record CompanyView(UUID id, String name, String logoUrl) {}
    record SkillView(UUID id, String name, boolean required, BigDecimal weight) {}
    record LanguageView(UUID id, String name, String minimumLevel, boolean required) {}
    record ModerationView(JobModerationAction lastAction, String reason, Instant actedAt) {}
    record JobSummary(UUID id, String title, CompanyView company, String city, String country,
            String workMode, String contractType, BigDecimal minimumExperienceYears,
            JobStatus status, Instant applicationDeadline, Instant publishedAt,
            String description, String educationLevel, List<SkillView> skills,
            List<LanguageView> languages, long version, Instant createdAt, Instant updatedAt,
            String companyVerification, ModerationView moderation,
            List<JobModerationAction> allowedActions) {}
    record Page<T>(List<T> items, int page, int size, long totalElements, int totalPages) {}
    record ModerationResult(JobSummary job, JobStatus previousStatus) {}
}
