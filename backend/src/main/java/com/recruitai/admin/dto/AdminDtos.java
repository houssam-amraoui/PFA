package com.recruitai.admin.dto;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobStatus;
import com.recruitai.user.api.UserRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class AdminDtos {
    private AdminDtos() {}

    public record AdminDashboard(Instant asOf, UserCounts users, CompanyCounts companies,
            JobCounts jobs, ApplicationCounts applications, long unreadNotificationCount) {}
    public record UserCounts(long total, long enabled, long disabled, Map<UserRole, Long> byRole) {}
    public record CompanyCounts(long total, Map<VerificationStatus, Long> byVerification) {}
    public record JobCounts(long total, Map<JobStatus, Long> byStatus) {}
    public record ApplicationCounts(long total, Map<ApplicationStatus, Long> byStatus) {}

    public record AdminMembership(UUID id, UUID companyId, String companyName, boolean active) {}
    public record AdminUser(UUID id, String firstName, String lastName, String email,
            UserRole role, boolean enabled, boolean emailVerified, long version,
            Instant createdAt, Instant updatedAt, AdminMembership membership,
            boolean canChangeEnabled) {}

    public record AdminCompany(UUID id, String name, String description, String industry,
            String website, String city, String country, String logoUrl, long version,
            VerificationStatus verificationStatus, String verificationReason,
            Instant verifiedAt, Instant createdAt, Instant updatedAt,
            long memberCount, long jobCount, List<VerificationStatus> allowedDecisions) {}

    public record AdminJobCompany(UUID id, String name, String logoUrl) {}
    public record AdminJobEligibility(boolean canApply, String reasonCode) {}
    public record AdminJobSkill(UUID id, String name, boolean required, BigDecimal weight) {}
    public record AdminJobLanguage(UUID id, String name, String minimumLevel, boolean required) {}
    public record AdminJobModeration(String lastAction, String reason, Instant actedAt) {}
    public record AdminJob(UUID id, String title, AdminJobCompany company, String city,
            String country, String workMode, String contractType, BigDecimal minimumExperienceYears,
            JobStatus status, Instant applicationDeadline, Instant publishedAt,
            AdminJobEligibility eligibility, Boolean favorite, String description,
            String educationLevel, List<AdminJobSkill> skills, List<AdminJobLanguage> languages,
            Object currentApplication, long version, Instant createdAt, Instant updatedAt,
            VerificationStatus companyVerification, AdminJobModeration moderation,
            List<String> allowedActions) {}

    public record PageResponse<T>(List<T> items, int page, int size,
            long totalElements, int totalPages) {}

    public record ChangeEnabledRequest(boolean enabled,
            @NotBlank @Size(max = 1000) String reason,
            @PositiveOrZero long version) {}
    public record VerificationRequest(@NotNull VerificationStatus status,
            @Size(max = 1000) String reason, @PositiveOrZero long version) {}
    public record ModerationRequest(@NotBlank @Size(max = 1000) String reason,
            @PositiveOrZero long version) {}
}
