package com.recruitai.interview.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Soonest bounded, nonterminal interview previews for role dashboards. */
public interface InterviewDashboardAccess {
    Summary candidate(UUID userId, String authenticatedRole, Instant asOf, int limit);
    Summary company(UUID companyId, UUID userId, String authenticatedRole, Instant asOf, int limit);

    record Summary(long upcomingCount, List<UpcomingInterview> upcoming) {}
    record DashboardJob(UUID id, String title) {}
    record DashboardCompany(UUID id, String name) {}
    record DashboardCandidate(UUID id, String displayName) {}
    record UpcomingInterview(UUID id, long version, UUID applicationId, Instant scheduledAt,
                         String timeZone, InterviewMode mode, String locationOrUrl, String instructions,
                         DashboardJob job, DashboardCompany company, DashboardCandidate candidate,
                         CandidateResponse candidateResponse, Instant createdAt, Instant updatedAt,
                         boolean canRespond, boolean canEdit) {}
}
