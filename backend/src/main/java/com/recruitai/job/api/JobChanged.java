package com.recruitai.job.api;

import java.time.Instant;
import java.util.UUID;

public record JobChanged(UUID jobId, UUID companyId, long contentRevision,
                         JobStatus status, JobChangeType changeType, Instant occurredAt) {}
