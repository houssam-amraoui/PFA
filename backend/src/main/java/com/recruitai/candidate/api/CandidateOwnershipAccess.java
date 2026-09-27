package com.recruitai.candidate.api;

import java.util.UUID;

/** Narrow candidate-identity lookup for candidate-owned cross-module use cases. */
public interface CandidateOwnershipAccess {
    UUID requireOwnedProfileId(UUID userId, String authenticatedRole);
}
