package com.recruitai.application.api;

import java.time.Instant;
import java.util.UUID;

public record ApplicationSubmitted(UUID eventId, UUID applicationId, UUID candidateProfileId,
        UUID candidateUserId, String candidateDisplayName, UUID jobId, String jobTitle,
        UUID companyId, Instant occurredAt) {}
