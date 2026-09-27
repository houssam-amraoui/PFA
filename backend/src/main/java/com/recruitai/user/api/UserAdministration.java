package com.recruitai.user.api;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Platform-administration reads and the user-owned enabled-state mutation. */
public interface UserAdministration {
    Counts counts();
    Page<UserSummary> search(String q, Set<UserRole> roles, Boolean enabled,
            String sort, int page, int size);
    Optional<UserSummary> findById(UUID userId);
    UserSummary changeEnabled(UUID userId, UUID actorUserId, boolean enabled,
            String reason, long expectedVersion);
    long enabledCount(UserRole role);

    record Counts(long total, long enabled, long disabled, Map<UserRole, Long> byRole) {}
    record UserSummary(UUID id, String firstName, String lastName, String email,
            UserRole role, boolean enabled, boolean emailVerified, long version,
            Instant createdAt, Instant updatedAt) {}
    record Page<T>(java.util.List<T> items, int page, int size,
            long totalElements, int totalPages) {}
}
