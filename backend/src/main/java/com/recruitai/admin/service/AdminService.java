package com.recruitai.admin.service;

import com.recruitai.admin.dto.AdminDtos.*;
import com.recruitai.application.api.ApplicationAdministration;
import com.recruitai.common.audit.AuditRecorder;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyAdministration;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobAdministration;
import com.recruitai.job.api.JobModerationAction;
import com.recruitai.job.api.JobStatus;
import com.recruitai.user.api.UserAdministration;
import com.recruitai.user.api.UserRole;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminService {
    private final UserAdministration users;
    private final CompanyAdministration companies;
    private final JobAdministration jobs;
    private final ApplicationAdministration applications;
    private final AuditRecorder audits;
    private final Clock clock;

    public AdminService(UserAdministration users, CompanyAdministration companies,
            JobAdministration jobs, ApplicationAdministration applications,
            AuditRecorder audits, Clock clock) {
        this.users = users;
        this.companies = companies;
        this.jobs = jobs;
        this.applications = applications;
        this.audits = audits;
        this.clock = clock;
    }

    public AdminDashboard dashboard() {
        var userCounts = users.counts();
        var companyCounts = companies.counts();
        var jobCounts = jobs.counts();
        var applicationCounts = applications.counts();
        return new AdminDashboard(clock.instant(),
                new UserCounts(userCounts.total(), userCounts.enabled(), userCounts.disabled(), userCounts.byRole()),
                new CompanyCounts(companyCounts.total(), companyCounts.byVerification()),
                new JobCounts(jobCounts.total(), jobCounts.byStatus()),
                new ApplicationCounts(applicationCounts.total(), applicationCounts.byStatus()),
                0L);
    }

    public PageResponse<AdminUser> users(UUID actorId, String q, Set<UserRole> roles,
            Boolean enabled, String sort, int page, int size) {
        var result = users.search(q, roles, enabled, sort, page, size);
        Map<UUID, CompanyAdministration.MembershipSummary> memberships = companies.membershipsForUsers(
                result.items().stream().map(UserAdministration.UserSummary::id).toList());
        long enabledPlatformAdmins = users.enabledCount(UserRole.PLATFORM_ADMIN);
        return new PageResponse<>(result.items().stream().map(user -> user(user, actorId,
                        memberships.get(user.id()), enabledPlatformAdmins)).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    public AdminUser user(UUID userId, UUID actorId) {
        UserAdministration.UserSummary user = users.findById(userId).orElseThrow(AdminService::userNotFound);
        var membership = companies.membershipsForUsers(List.of(userId)).get(userId);
        return user(user, actorId, membership, users.enabledCount(UserRole.PLATFORM_ADMIN));
    }

    @Transactional
    public AdminUser changeEnabled(UUID userId, UUID actorId, ChangeEnabledRequest request) {
        UserAdministration.UserSummary current = users.findById(userId).orElseThrow(AdminService::userNotFound);
        if (!request.enabled() && current.enabled() && current.role() == UserRole.COMPANY_ADMIN) {
            companies.assertCanDisableAdministrator(userId);
        }
        UserAdministration.UserSummary changed = users.changeEnabled(userId, actorId, request.enabled(),
                request.reason().trim(), request.version());
        if (current.enabled() != changed.enabled()) {
            audits.record(actorId, changed.enabled() ? "USER_ENABLED" : "USER_DISABLED", "USER", userId,
                    Map.of("reason", request.reason().trim(), "enabled", changed.enabled()));
        }
        var membership = companies.membershipsForUsers(List.of(userId)).get(userId);
        return user(changed, actorId, membership, users.enabledCount(UserRole.PLATFORM_ADMIN));
    }

    public PageResponse<AdminCompany> companies(String q, Set<VerificationStatus> statuses,
            String sort, int page, int size) {
        var result = companies.search(q, statuses, sort, page, size);
        Map<UUID, Long> jobCounts = jobs.countsByCompany(
                result.items().stream().map(CompanyAdministration.CompanySummary::id).toList());
        return new PageResponse<>(result.items().stream()
                .map(company -> company(company, jobCounts.getOrDefault(company.id(), 0L))).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    public AdminCompany company(UUID companyId) {
        var company = companies.findById(companyId).orElseThrow(AdminService::companyNotFound);
        long jobCount = jobs.countsByCompany(List.of(companyId)).getOrDefault(companyId, 0L);
        return company(company, jobCount);
    }

    @Transactional
    public AdminCompany decideCompany(UUID companyId, UUID actorId, VerificationRequest request) {
        var result = companies.decideVerification(companyId, actorId, request.status(),
                request.reason(), request.version());
        if (result.changed()) {
            var metadata = new java.util.LinkedHashMap<String, Object>();
            metadata.put("fromStatus", result.previousStatus().name());
            metadata.put("status", request.status().name());
            if (request.reason() != null && !request.reason().trim().isEmpty())
                metadata.put("reason", request.reason().trim());
            audits.record(actorId, request.status() == VerificationStatus.VERIFIED
                            ? "COMPANY_VERIFIED" : "COMPANY_REJECTED",
                    "COMPANY", companyId, metadata);
        }
        long jobCount = jobs.countsByCompany(List.of(companyId)).getOrDefault(companyId, 0L);
        return company(result.company(), jobCount);
    }

    public PageResponse<AdminJob> jobs(String q, Set<JobStatus> statuses, UUID companyId,
            Set<VerificationStatus> verificationStatuses, String sort, int page, int size) {
        Set<String> verificationNames = verificationStatuses.stream()
                .map(Enum::name).collect(Collectors.toUnmodifiableSet());
        var result = jobs.search(q, statuses, companyId, verificationNames, sort, page, size);
        return new PageResponse<>(result.items().stream().map(AdminService::job).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    public AdminJob job(UUID jobId) {
        return job(jobs.findById(jobId).orElseThrow(AdminService::jobNotFound));
    }

    @Transactional
    public AdminJob moderateJob(UUID jobId, UUID actorId, JobModerationAction action,
            ModerationRequest request) {
        var result = jobs.moderate(jobId, actorId, action, request.reason().trim(), request.version());
        audits.record(actorId, action == JobModerationAction.CLOSE ? "JOB_CLOSED" : "JOB_ARCHIVED",
                "JOB", jobId, Map.of("reason", request.reason().trim(),
                        "action", action.name(), "fromStatus", result.previousStatus().name()));
        return job(result.job());
    }

    private static AdminUser user(UserAdministration.UserSummary user, UUID actorId,
            CompanyAdministration.MembershipSummary membership, long enabledPlatformAdmins) {
        boolean canChange = !user.enabled()
                || (!user.id().equals(actorId)
                    && (user.role() != UserRole.PLATFORM_ADMIN || enabledPlatformAdmins > 1)
                    && (membership == null || membership.canDisableAdministrator()));
        AdminMembership adminMembership = membership == null ? null : new AdminMembership(
                membership.id(), membership.companyId(), membership.companyName(), membership.active());
        return new AdminUser(user.id(), user.firstName(), user.lastName(), user.email(), user.role(),
                user.enabled(), user.emailVerified(), user.version(), user.createdAt(), user.updatedAt(),
                adminMembership, canChange);
    }

    private static AdminCompany company(CompanyAdministration.CompanySummary company, long jobCount) {
        List<VerificationStatus> allowed = switch (company.verificationStatus()) {
            case PENDING -> List.of(VerificationStatus.VERIFIED, VerificationStatus.REJECTED);
            case VERIFIED -> List.of(VerificationStatus.REJECTED);
            case REJECTED -> List.of(VerificationStatus.VERIFIED);
        };
        return new AdminCompany(company.id(), company.name(), company.description(), company.industry(),
                company.website(), company.city(), company.country(), company.logoUrl(), company.version(),
                company.verificationStatus(), company.verificationReason(),
                company.verificationStatus() == VerificationStatus.VERIFIED
                        ? company.verificationDecidedAt() : null,
                company.createdAt(), company.updatedAt(), company.memberCount(), jobCount, allowed);
    }

    private static AdminJob job(JobAdministration.JobSummary job) {
        return new AdminJob(job.id(), job.title(), new AdminJobCompany(job.company().id(),
                job.company().name(), job.company().logoUrl()), job.city(), job.country(), job.workMode(),
                job.contractType(), job.minimumExperienceYears(), job.status(), job.applicationDeadline(),
                job.publishedAt(), new AdminJobEligibility(false, "CANDIDATE_REQUIRED"), null,
                job.description(), job.educationLevel(), job.skills().stream().map(skill ->
                        new AdminJobSkill(skill.id(), skill.name(), skill.required(), skill.weight())).toList(),
                job.languages().stream().map(language -> new AdminJobLanguage(language.id(),
                        language.name(), language.minimumLevel(), language.required())).toList(), null,
                job.version(), job.createdAt(), job.updatedAt(),
                VerificationStatus.valueOf(job.companyVerification()),
                new AdminJobModeration(job.moderation().lastAction() == null ? null
                        : job.moderation().lastAction().name(), job.moderation().reason(),
                        job.moderation().actedAt()),
                job.allowedActions().stream().map(Enum::name).toList());
    }

    private static ApiException userNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User was not found.");
    }

    private static ApiException companyNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Company was not found.");
    }

    private static ApiException jobNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Job was not found.");
    }
}
