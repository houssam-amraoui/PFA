package com.recruitai.application.api;

import java.time.Instant;
import java.util.UUID;

public record ApplicationStatusChanged(UUID eventId, UUID applicationId, UUID candidateProfileId,
        UUID candidateUserId, UUID jobId, String jobTitle, UUID companyId,
        ApplicationStatus previousStatus, ApplicationStatus currentStatus,
        UUID actorUserId, Instant occurredAt) {}
