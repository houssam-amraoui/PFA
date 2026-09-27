package com.recruitai.application.api;

import java.util.Optional;
import java.util.UUID;

/** Read-only matching projection. It remains empty until the application slice is installed. */
public interface ApplicationMatchAccess {
    Optional<LatestApplication> findLatest(UUID candidateProfileId, UUID jobId);
    record LatestApplication(UUID id, String status, UUID cvId) {}
}
