package com.recruitai.application.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Scoped counts and bounded application previews for role dashboards. */
public interface ApplicationDashboardAccess {
    CandidateSummary candidate(UUID userId, String authenticatedRole, int limit);
    CompanySummary company(UUID companyId, UUID userId, String authenticatedRole, int limit);

    record CandidateSummary(long total, Map<ApplicationStatus, Long> byStatus,
                            List<CandidateApplicationPreview> recent) {}
    record CompanySummary(long total, long newCount, Map<ApplicationStatus, Long> byStatus,
                          List<CompanyApplicationPreview> recent) {}
    record DashboardCompany(UUID id, String name) {}
    record DashboardJob(UUID id, String title, DashboardCompany company) {}
    record CandidateApplicationPreview(UUID id, long version, DashboardJob job, ApplicationStatus currentStatus,
                           Instant submittedAt, Instant updatedAt) {}
    record DashboardCandidate(UUID id, String displayName) {}
    record CompanyApplicationPreview(UUID id, long version, DashboardJob job,
                                    ApplicationStatus currentStatus, Instant submittedAt,
                                    Instant updatedAt, DashboardCandidate candidate) {}
}
