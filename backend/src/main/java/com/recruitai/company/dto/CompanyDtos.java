package com.recruitai.company.dto;

import com.recruitai.company.api.VerificationStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CompanyDtos {
    private CompanyDtos() {}

    public record CreateCompanyRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 10000) String description,
            @Size(max = 200) String industry,
            @Size(max = 2048) String website,
            @Size(max = 100) String city,
            @Pattern(regexp = "[A-Z]{2}") String country) {}

    public record UpdateCompanyRequest(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 10000) String description,
            @Size(max = 200) String industry,
            @Size(max = 2048) String website,
            @Size(max = 100) String city,
            @Pattern(regexp = "[A-Z]{2}") String country,
            @PositiveOrZero long version) {}

    public record CompanyCapabilities(boolean canEdit, boolean canManageMembers, boolean canPublish) {}

    public sealed interface CompanyResponse permits PublicCompany, CompanyView {}

    public record PublicCompany(UUID id, String name, String description, String industry,
            String website, String city, String country, String logoUrl) implements CompanyResponse {}

    public record CompanyView(UUID id, String name, String description, String industry,
            String website, String city, String country, String logoUrl, long version,
            VerificationStatus verificationStatus, String verificationReason,
            Instant createdAt, Instant updatedAt, CompanyCapabilities capabilities) implements CompanyResponse {}

    public record MemberIdentity(UUID id, String firstName, String lastName, String email,
            com.recruitai.user.api.UserRole role, boolean enabled, boolean emailVerified, long version) {}

    public record MemberView(UUID id, UUID companyId, MemberIdentity user,
            com.recruitai.company.api.MembershipRole role, boolean active, long version,
            Instant createdAt, boolean canChangeActive) {}

    public record PageResponse<T>(List<T> items, int page, int size,
            long totalElements, int totalPages) {}

    public record InviteMemberRequest(@NotBlank @Email @Size(max = 254) String email) {}

    public record InvitationView(UUID id, UUID companyId, String email,
            com.recruitai.company.api.InvitationStatus status, Instant expiresAt, Instant createdAt) {}

    public record UpdateMemberRequest(boolean active, @PositiveOrZero long version) {}
}
