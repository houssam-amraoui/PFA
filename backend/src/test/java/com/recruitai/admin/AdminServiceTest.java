package com.recruitai.admin;

import com.recruitai.admin.dto.AdminDtos.ChangeEnabledRequest;
import com.recruitai.admin.dto.AdminDtos.VerificationRequest;
import com.recruitai.admin.dto.AdminDtos.ModerationRequest;
import com.recruitai.admin.service.AdminService;
import com.recruitai.application.api.ApplicationAdministration;
import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.common.audit.AuditRecorder;
import com.recruitai.company.api.CompanyAdministration;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobAdministration;
import com.recruitai.job.api.JobStatus;
import com.recruitai.job.api.JobModerationAction;
import com.recruitai.user.api.UserAdministration;
import com.recruitai.user.api.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-26T10:00:00Z");
    @Mock UserAdministration users;
    @Mock CompanyAdministration companies;
    @Mock JobAdministration jobs;
    @Mock ApplicationAdministration applications;
    @Mock AuditRecorder audits;
    private AdminService service;

    @BeforeEach
    void setUp() {
        service = new AdminService(users, companies, jobs, applications, audits,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void dashboardComposesOwnerModuleCounts() {
        when(users.counts()).thenReturn(new UserAdministration.Counts(4, 3, 1,
                Map.of(UserRole.CANDIDATE, 4L)));
        when(companies.counts()).thenReturn(new CompanyAdministration.Counts(2,
                Map.of(VerificationStatus.PENDING, 2L)));
        when(jobs.counts()).thenReturn(new JobAdministration.Counts(5,
                Map.of(JobStatus.PUBLISHED, 5L)));
        when(applications.counts()).thenReturn(new ApplicationAdministration.Counts(6,
                Map.of(ApplicationStatus.SUBMITTED, 6L)));

        var result = service.dashboard();

        assertThat(result.asOf()).isEqualTo(NOW);
        assertThat(result.users().disabled()).isEqualTo(1);
        assertThat(result.companies().total()).isEqualTo(2);
        assertThat(result.jobs().byStatus()).containsEntry(JobStatus.PUBLISHED, 5L);
        assertThat(result.applications().total()).isEqualTo(6);
        assertThat(result.unreadNotificationCount()).isZero();
    }

    @Test
    void userListAddsSafeMembershipAndCapabilityWithoutCredentials() {
        UUID actorId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        var user = user(userId, UserRole.COMPANY_ADMIN, true, 3);
        when(users.search("ada", Set.of(UserRole.COMPANY_ADMIN), true,
                "email,asc", 0, 20)).thenReturn(new UserAdministration.Page<>(List.of(user), 0, 20, 1, 1));
        when(companies.membershipsForUsers(List.of(userId))).thenReturn(Map.of(userId,
                new CompanyAdministration.MembershipSummary(UUID.randomUUID(), companyId,
                        "Atlas", MembershipRole.COMPANY_ADMIN, true, false)));
        when(users.enabledCount(UserRole.PLATFORM_ADMIN)).thenReturn(2L);

        var result = service.users(actorId, "ada", Set.of(UserRole.COMPANY_ADMIN),
                true, "email,asc", 0, 20);

        assertThat(result.items()).singleElement().satisfies(value -> {
            assertThat(value.email()).isEqualTo("ada@example.test");
            assertThat(value.membership().companyName()).isEqualTo("Atlas");
            assertThat(value.canChangeEnabled()).isFalse();
        });
    }

    @Test
    void disablingCompanyAdministratorChecksCompanyGuardAndAuditsReason() {
        UUID actorId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        var before = user(userId, UserRole.COMPANY_ADMIN, true, 4);
        var after = user(userId, UserRole.COMPANY_ADMIN, false, 5);
        when(users.findById(userId)).thenReturn(Optional.of(before));
        when(users.changeEnabled(userId, actorId, false, "policy breach", 4)).thenReturn(after);
        when(companies.membershipsForUsers(List.of(userId))).thenReturn(Map.of());
        when(users.enabledCount(UserRole.PLATFORM_ADMIN)).thenReturn(2L);

        var result = service.changeEnabled(userId, actorId,
                new ChangeEnabledRequest(false, " policy breach ", 4));

        assertThat(result.enabled()).isFalse();
        verify(companies).assertCanDisableAdministrator(userId);
        verify(audits).record(actorId, "USER_DISABLED", "USER", userId, Map.of(
                "reason", "policy breach", "enabled", false));
    }

    @Test
    void companySearchAddsJobCountsAndStateValidDecisions() {
        UUID companyId = UUID.randomUUID();
        var company = new CompanyAdministration.CompanySummary(companyId, "Atlas", null,
                "Software", null, "Rabat", "MA", null, 2,
                VerificationStatus.PENDING, null, null, NOW, NOW, 3);
        when(companies.search(null, Set.of(VerificationStatus.PENDING), null, 0, 20))
                .thenReturn(new CompanyAdministration.Page<>(List.of(company), 0, 20, 1, 1));
        when(jobs.countsByCompany(List.of(companyId))).thenReturn(Map.of(companyId, 7L));

        var result = service.companies(null, Set.of(VerificationStatus.PENDING), null, 0, 20);

        assertThat(result.items()).singleElement().satisfies(value -> {
            assertThat(value.memberCount()).isEqualTo(3);
            assertThat(value.jobCount()).isEqualTo(7);
            assertThat(value.allowedDecisions()).containsExactly(
                    VerificationStatus.VERIFIED, VerificationStatus.REJECTED);
        });
    }

    @Test
    void companyVerificationDecisionIsAuditedWithTransition() {
        UUID actorId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        var changed = new CompanyAdministration.CompanySummary(companyId, "Atlas", null,
                "Software", null, null, null, null, 3, VerificationStatus.VERIFIED,
                null, NOW, NOW, NOW, 2);
        when(companies.decideVerification(companyId, actorId, VerificationStatus.VERIFIED,
                null, 2)).thenReturn(new CompanyAdministration.DecisionResult(
                        changed, VerificationStatus.PENDING, true));
        when(jobs.countsByCompany(List.of(companyId))).thenReturn(Map.of(companyId, 4L));

        var result = service.decideCompany(companyId, actorId,
                new VerificationRequest(VerificationStatus.VERIFIED, null, 2));

        assertThat(result.verificationStatus()).isEqualTo(VerificationStatus.VERIFIED);
        assertThat(result.jobCount()).isEqualTo(4);
        verify(audits).record(actorId, "COMPANY_VERIFIED", "COMPANY", companyId,
                Map.of("fromStatus", "PENDING", "status", "VERIFIED"));
    }

    @Test
    void jobModerationIsDelegatedAndAuditedWithoutHiringAccess() {
        UUID actorId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        var summary = job(jobId, JobStatus.CLOSED, JobModerationAction.CLOSE);
        when(jobs.moderate(jobId, actorId, JobModerationAction.CLOSE,
                "unsafe listing", 1)).thenReturn(new JobAdministration.ModerationResult(
                        summary, JobStatus.PUBLISHED));

        var result = service.moderateJob(jobId, actorId, JobModerationAction.CLOSE,
                new ModerationRequest(" unsafe listing ", 1));

        assertThat(result.status()).isEqualTo(JobStatus.CLOSED);
        assertThat(result.eligibility().canApply()).isFalse();
        assertThat(result.favorite()).isNull();
        verify(audits).record(actorId, "JOB_CLOSED", "JOB", jobId, Map.of(
                "reason", "unsafe listing", "action", "CLOSE", "fromStatus", "PUBLISHED"));
    }

    private static UserAdministration.UserSummary user(UUID id, UserRole role,
            boolean enabled, long version) {
        return new UserAdministration.UserSummary(id, "Ada", "Lovelace", "ada@example.test",
                role, enabled, true, version, NOW, NOW);
    }

    private static JobAdministration.JobSummary job(UUID id, JobStatus status,
            JobModerationAction action) {
        return new JobAdministration.JobSummary(id, "Backend Engineer",
                new JobAdministration.CompanyView(UUID.randomUUID(), "Atlas", null),
                "Rabat", "MA", "HYBRID", "FULL_TIME", null, status,
                NOW.plusSeconds(3600), NOW, "Build services", "BACHELOR",
                List.of(), List.of(), 2, NOW, NOW, "VERIFIED",
                new JobAdministration.ModerationView(action, "unsafe listing", NOW),
                List.of(JobModerationAction.ARCHIVE));
    }
}
