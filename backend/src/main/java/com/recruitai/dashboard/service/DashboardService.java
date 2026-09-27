package com.recruitai.dashboard.service;

import com.recruitai.application.api.ApplicationDashboardAccess;
import com.recruitai.candidate.api.CandidateDashboardAccess;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyDirectory;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanySummary;
import com.recruitai.cv.api.CvDashboardAccess;
import com.recruitai.dashboard.dto.DashboardDtos.CandidateDashboard;
import com.recruitai.dashboard.dto.DashboardDtos.ProfileSummary;
import com.recruitai.interview.api.InterviewDashboardAccess;
import com.recruitai.job.api.JobDashboardAccess;
import com.recruitai.matching.api.MatchingDashboardAccess;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {
    static final int PREVIEW_LIMIT = 5;

    private final CandidateDashboardAccess candidates;
    private final CvDashboardAccess cvs;
    private final MatchingDashboardAccess matching;
    private final ApplicationDashboardAccess applications;
    private final InterviewDashboardAccess interviews;
    private final CompanyMembershipReader memberships;
    private final CompanyDirectory companies;
    private final JobDashboardAccess jobs;
    private final Clock clock;

    public DashboardService(CandidateDashboardAccess candidates, CvDashboardAccess cvs,
            MatchingDashboardAccess matching, ApplicationDashboardAccess applications,
            InterviewDashboardAccess interviews, CompanyMembershipReader memberships,
            CompanyDirectory companies, JobDashboardAccess jobs, Clock clock) {
        this.candidates = candidates;
        this.cvs = cvs;
        this.matching = matching;
        this.applications = applications;
        this.interviews = interviews;
        this.memberships = memberships;
        this.companies = companies;
        this.jobs = jobs;
        this.clock = clock;
    }

    public CandidateDashboard candidate(UUID userId, String role) {
        Instant asOf = clock.instant();
        CandidateDashboardAccess.ProfileSummary profile = candidates.profile(userId, role);
        return new CandidateDashboard(asOf,
                new ProfileSummary(profile.version(), profile.missingSections()),
                cvs.summary(userId, role), matching.candidate(userId, role, PREVIEW_LIMIT),
                applications.candidate(userId, role, PREVIEW_LIMIT),
                interviews.candidate(userId, role, asOf, PREVIEW_LIMIT), 0L);
    }

    public com.recruitai.dashboard.dto.DashboardDtos.CompanyDashboard company(
            UUID companyId, UUID userId, String role) {
        var membership = memberships.findByUserId(userId)
                .filter(value -> value.active() && value.companyId().equals(companyId)
                        && value.role().name().equals(role))
                .orElseThrow(DashboardService::notFound);
        CompanySummary company = companies.findById(membership.companyId()).orElseThrow(DashboardService::notFound);
        Instant asOf = clock.instant();
        return new com.recruitai.dashboard.dto.DashboardDtos.CompanyDashboard(asOf,
                new com.recruitai.dashboard.dto.DashboardDtos.CompanySummary(
                        company.id(), company.name(), company.verificationStatus()),
                jobs.company(companyId, userId, role, PREVIEW_LIMIT),
                applications.company(companyId, userId, role, PREVIEW_LIMIT),
                interviews.company(companyId, userId, role, asOf, PREVIEW_LIMIT), 0L);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Dashboard was not found.");
    }
}
