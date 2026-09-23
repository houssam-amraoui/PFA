package com.recruitai.user.api;

import java.time.Instant;
import java.util.UUID;

public record UserAccount(UUID id, String firstName, String lastName, String email, String passwordHash,
                          UserRole role, boolean enabled, Instant emailVerifiedAt, long securityVersion,
                          long version) {
    public boolean emailVerified() { return emailVerifiedAt != null; }
}
