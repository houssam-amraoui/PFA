package com.recruitai.candidate.api;

import java.util.UUID;

/** Candidate identity exposed to the application module without exporting a managed profile. */
public interface CandidateApplicationAccess {
    CandidateOwner lockOwnedCandidate(UUID userId, String authenticatedRole);
    CandidateOwner requireOwnedCandidate(UUID userId, String authenticatedRole);

    record CandidateOwner(UUID profileId, UUID userId, String displayName, String role) {}
}
