package com.recruitai.company.api;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Company-owned reads and lockout guard used by platform administration. */
public interface CompanyAdministration {
    Counts counts();
    Page<CompanySummary> search(String q, Set<VerificationStatus> statuses,
            String sort, int page, int size);
    Optional<CompanySummary> findById(UUID companyId);
    DecisionResult decideVerification(UUID companyId, UUID actorId, VerificationStatus status,
            String reason, long expectedVersion);
    Map<UUID, MembershipSummary> membershipsForUsers(Collection<UUID> userIds);
    void assertCanDisableAdministrator(UUID userId);

    record Counts(long total, Map<VerificationStatus, Long> byVerification) {}
    record CompanySummary(UUID id, String name, String description, String industry,
            String website, String city, String country, String logoUrl, long version,
            VerificationStatus verificationStatus, String verificationReason,
            Instant verificationDecidedAt, Instant createdAt, Instant updatedAt,
            long memberCount) {}
    record MembershipSummary(UUID id, UUID companyId, String companyName,
            MembershipRole role, boolean active, boolean canDisableAdministrator) {}
    record Page<T>(java.util.List<T> items, int page, int size,
            long totalElements, int totalPages) {}
    record DecisionResult(CompanySummary company, VerificationStatus previousStatus,
            boolean changed) {}
}
