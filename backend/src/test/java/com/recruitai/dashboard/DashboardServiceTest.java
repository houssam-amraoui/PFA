package com.recruitai.dashboard;

import com.recruitai.application.api.ApplicationDashboardAccess;
import com.recruitai.candidate.api.CandidateDashboardAccess;
import com.recruitai.candidate.api.Readiness;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyDirectory;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanyMembershipSnapshot;
import com.recruitai.company.api.CompanySummary;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.cv.api.CvDashboardAccess;
import com.recruitai.dashboard.service.DashboardService;
import com.recruitai.interview.api.InterviewDashboardAccess;
import com.recruitai.job.api.JobDashboardAccess;
import com.recruitai.matching.api.MatchingDashboardAccess;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-26T08:00:00Z");
    @Mock CandidateDashboardAccess candidates;
    @Mock CvDashboardAccess cvs;
    @Mock MatchingDashboardAccess matching;
    @Mock ApplicationDashboardAccess applications;
    @Mock InterviewDashboardAccess interviews;
    @Mock CompanyMembershipReader memberships;
    @Mock CompanyDirectory companies;
    @Mock JobDashboardAccess jobs;
    private DashboardService service;

    @BeforeEach
    void setUp() {
        service = new DashboardService(candidates, cvs, matching, applications, interviews,
                memberships, companies, jobs, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void candidateDashboardUsesOneAggregationTimeAndFiveItemPreviews() {
        UUID userId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        when(candidates.profile(userId, "CANDIDATE")).thenReturn(new CandidateDashboardAccess.ProfileSummary(
                profileId, 7, Set.of(CandidateDashboardAccess.MissingSection.PREFERENCES)));
        when(cvs.summary(userId, "CANDIDATE")).thenReturn(
                new CvDashboardAccess.Summary(0, null, 0, 0, 0, 0, null));
        when(matching.candidate(userId, "CANDIDATE", 5)).thenReturn(new MatchingDashboardAccess.Summary(
                new MatchingDashboardAccess.DashboardReadiness(
                        Readiness.NOT_READY, Readiness.NOT_READY, "NO_ANALYZED_PROFILE", NOW), 0, java.util.List.of()));
        when(applications.candidate(userId, "CANDIDATE", 5)).thenReturn(
                new ApplicationDashboardAccess.CandidateSummary(0, Map.of(), java.util.List.of()));
        when(interviews.candidate(userId, "CANDIDATE", NOW, 5)).thenReturn(
                new InterviewDashboardAccess.Summary(0, java.util.List.of()));

        var result = service.candidate(userId, "CANDIDATE");

        assertThat(result.asOf()).isEqualTo(NOW);
        assertThat(result.profile().version()).isEqualTo(7);
        assertThat(result.profile().missingSections())
                .containsExactly(CandidateDashboardAccess.MissingSection.PREFERENCES);
        assertThat(result.unreadNotificationCount()).isZero();
        verify(matching).candidate(userId, "CANDIDATE", 5);
        verify(applications).candidate(userId, "CANDIDATE", 5);
        verify(interviews).candidate(userId, "CANDIDATE", NOW, 5);
    }

    @Test
    void companyDashboardReturnsNotFoundBeforeReadingAnotherCompany() {
        UUID userId = UUID.randomUUID();
        UUID requestedCompanyId = UUID.randomUUID();
        UUID ownCompanyId = UUID.randomUUID();
        when(memberships.findByUserId(userId)).thenReturn(Optional.of(new CompanyMembershipSnapshot(
                UUID.randomUUID(), ownCompanyId, MembershipRole.RECRUITER, true, VerificationStatus.VERIFIED)));

        assertThatThrownBy(() -> service.company(requestedCompanyId, userId, "RECRUITER"))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("NOT_FOUND"));
        verifyNoInteractions(companies, jobs, applications, interviews);
    }

    @Test
    void companyDashboardScopesEverySummaryAndUsesFiveItemPreviews() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        when(memberships.findByUserId(userId)).thenReturn(Optional.of(new CompanyMembershipSnapshot(
                UUID.randomUUID(), companyId, MembershipRole.COMPANY_ADMIN, true, VerificationStatus.VERIFIED)));
        when(companies.findById(companyId)).thenReturn(Optional.of(
                new CompanySummary(companyId, "Atlas", null, VerificationStatus.VERIFIED)));
        when(jobs.company(companyId, userId, "COMPANY_ADMIN", 5)).thenReturn(
                new JobDashboardAccess.Summary(0, Map.of(), java.util.List.of()));
        when(applications.company(companyId, userId, "COMPANY_ADMIN", 5)).thenReturn(
                new ApplicationDashboardAccess.CompanySummary(0, 0, Map.of(), java.util.List.of()));
        when(interviews.company(companyId, userId, "COMPANY_ADMIN", NOW, 5)).thenReturn(
                new InterviewDashboardAccess.Summary(0, java.util.List.of()));

        var result = service.company(companyId, userId, "COMPANY_ADMIN");

        assertThat(result.asOf()).isEqualTo(NOW);
        assertThat(result.company().id()).isEqualTo(companyId);
        assertThat(result.company().verificationStatus()).isEqualTo(VerificationStatus.VERIFIED);
        verify(jobs).company(companyId, userId, "COMPANY_ADMIN", 5);
        verify(applications).company(companyId, userId, "COMPANY_ADMIN", 5);
        verify(interviews).company(companyId, userId, "COMPANY_ADMIN", NOW, 5);
    }
}
