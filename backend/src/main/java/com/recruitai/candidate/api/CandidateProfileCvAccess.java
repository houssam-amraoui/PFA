package com.recruitai.candidate.api;

import java.time.Instant;
import java.util.UUID;

public interface CandidateProfileCvAccess {
    CandidateProfileReference requireOwned(UUID userId, String authenticatedRole);
    CandidateProfileReference lockOwned(UUID userId, String authenticatedRole, long expectedVersion);
    CandidateProfileReference lockOwned(UUID userId, String authenticatedRole);
    void primaryCvChanged(UUID profileId, Instant changedAt);
    void detachSourceAnalysis(UUID profileId, UUID analysisId, Instant changedAt);

    record CandidateProfileReference(UUID id, UUID userId, long version, UUID sourceAnalysisId) {
        public CandidateProfileReference(UUID id, UUID userId, long version) {
            this(id, userId, version, null);
        }
    }
}
