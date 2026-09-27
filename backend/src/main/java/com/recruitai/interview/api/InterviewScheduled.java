package com.recruitai.interview.api;

import java.time.Instant;
import java.util.UUID;

public record InterviewScheduled(UUID eventId, UUID interviewId, UUID applicationId,
        UUID candidateUserId, UUID jobId, String jobTitle, UUID companyId,
        Instant scheduledAt, Instant occurredAt) {}
