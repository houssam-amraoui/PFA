package com.recruitai.user.api;

import java.time.Instant;
import java.util.UUID;

public record UserCreated(UUID userId, UserRole role, Instant occurredAt) {}
