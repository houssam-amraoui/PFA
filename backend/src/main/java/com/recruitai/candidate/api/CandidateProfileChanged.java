package com.recruitai.candidate.api;

import java.time.Instant;
import java.util.UUID;

public record CandidateProfileChanged(UUID profileId, UUID userId, long profileRevision, Instant occurredAt) {}
