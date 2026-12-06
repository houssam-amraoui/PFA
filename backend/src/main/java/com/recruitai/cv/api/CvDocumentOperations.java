package com.recruitai.cv.api;

import java.time.Instant;
import java.util.UUID;
import org.springframework.core.io.Resource;

public interface CvDocumentOperations {
    CvDownloadDescriptor ownedDownload(UUID cvId, UUID userId, String role);
    CvDownloadDescriptor authorizedDownload(UUID cvId);
    Resource content(String storageKey);
    CvDeletion markOwnedDeletion(UUID cvId, UUID userId, String role, long version, boolean retained);
    void cleanupDeletion(UUID cvId);

    record CvDownloadDescriptor(UUID id, String originalFilename, String mimeType,
                                long sizeBytes, String storageKey) {}
    record CvDeletion(UUID id, String deletionState, Instant pendingSince,
                      UUID candidateProfileId, UUID sourceAnalysisId) {}
}
