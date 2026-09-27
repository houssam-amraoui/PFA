package com.recruitai.dashboard.dto;

import com.recruitai.application.api.ApplicationDashboardAccess;
import com.recruitai.candidate.api.CandidateDashboardAccess.MissingSection;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.cv.api.CvDashboardAccess;
import com.recruitai.interview.api.InterviewDashboardAccess;
import com.recruitai.job.api.JobDashboardAccess;
import com.recruitai.matching.api.MatchingDashboardAccess;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public final class DashboardDtos {
    private DashboardDtos() {}

    public record ProfileSummary(long version, Set<MissingSection> missingSections) {}
    public record CandidateDashboard(Instant asOf, ProfileSummary profile,
            CvDashboardAccess.Summary cvs, MatchingDashboardAccess.Summary recommendations,
            ApplicationDashboardAccess.CandidateSummary applications,
            InterviewDashboardAccess.Summary interviews, long unreadNotificationCount) {}

    public record CompanySummary(UUID id, String name, VerificationStatus verificationStatus) {}
    public record CompanyDashboard(Instant asOf, CompanySummary company,
            JobDashboardAccess.Summary jobs, ApplicationDashboardAccess.CompanySummary applications,
            InterviewDashboardAccess.Summary interviews, long unreadNotificationCount) {}
}
