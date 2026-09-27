package com.recruitai.cv.api;

import java.time.Instant;
import java.util.UUID;

public record CandidateAnalysisAdopted(UUID profileId, UUID analysisId,
        long profileRevision, Instant occurredAt) {}
