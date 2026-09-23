package com.recruitai.common.security;

import java.util.UUID;

public record AuthenticatedUser(UUID userId, UUID sessionId, String role, long securityVersion) {}
