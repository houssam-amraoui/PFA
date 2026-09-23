package com.recruitai.user.api;

import java.time.Instant;

public record CreateUserCommand(String firstName, String lastName, String normalizedEmail, String passwordHash,
                                UserRole role, Instant emailVerifiedAt, String termsVersion,
                                Instant termsAcceptedAt) {}
