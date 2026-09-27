package com.recruitai.job.api;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.WorkMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.recruitai.company.api.VerificationStatus;

/** Immutable job data exposed specifically to the matching module. */
public interface JobMatchingAccess {
    Optional<JobMatchSource> findById(UUID jobId);
    Optional<JobMatchSource> findEligible(UUID jobId, Instant now);
    JobMatchSourcePage findEligible(Instant now, int page, int size);
    Optional<JobMatchSource> findOwned(UUID jobId, UUID userId, String role);
    Optional<JobMatchSource> findOwnedEligible(UUID jobId, UUID userId, String role, Instant now);

    record JobMatchSource(UUID id, UUID companyId, String companyName, String companyLogoUrl,
            VerificationStatus companyVerificationStatus,
            String title, String description, String city, String country, WorkMode workMode,
            ContractType contractType, BigDecimal minimumExperienceYears,
            EducationLevel educationLevel, JobStatus status, Instant applicationDeadline,
            Instant publishedAt, long contentRevision, List<SkillRequirement> skills,
            List<LanguageRequirement> languages) {}
    record SkillRequirement(UUID id, String name, boolean required, BigDecimal weight) {}
    record LanguageRequirement(UUID id, String name, LanguageLevel minimumLevel, boolean required) {}
    record JobMatchSourcePage(List<JobMatchSource> items, boolean hasNext) {}
}
