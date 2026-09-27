package com.recruitai.job.api;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.Readiness;
import com.recruitai.candidate.api.WorkMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Company-scoped job counts and bounded recent-job preview. */
public interface JobDashboardAccess {
    Summary company(UUID companyId, UUID userId, String authenticatedRole, int limit);

    record Summary(long total, Map<JobStatus, Long> byStatus, List<RecentJob> recent) {}
    record DashboardCompany(UUID id, String name, String logoUrl) {}
    record DashboardEligibility(boolean canApply, String reasonCode) {}
    record DashboardSkill(UUID id, String name, boolean required, BigDecimal weight) {}
    record DashboardLanguage(UUID id, String name, LanguageLevel minimumLevel, boolean required) {}
    record DashboardReadiness(Readiness embedding, Readiness matching, String reasonCode, Instant updatedAt) {}
    record DashboardCurrentApplication(UUID id, String status) {}
    record RecentJob(UUID id, String title, DashboardCompany company, String city, String country,
                      WorkMode workMode, ContractType contractType, BigDecimal minimumExperienceYears,
                      JobStatus status, Instant applicationDeadline, Instant publishedAt,
                      DashboardEligibility eligibility, Boolean favorite, String description,
                      EducationLevel educationLevel, List<DashboardSkill> skills, List<DashboardLanguage> languages,
                      DashboardCurrentApplication currentApplication, long version, Instant createdAt, Instant updatedAt,
                      UUID createdByUserId, DashboardReadiness readiness, int applicationCount,
                      Set<JobAction> allowedActions) {}
}
