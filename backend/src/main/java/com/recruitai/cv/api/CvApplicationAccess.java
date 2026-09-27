package com.recruitai.cv.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Exact CV snapshot metadata exposed to the application module. */
public interface CvApplicationAccess {
    ApplicationCv lockOwnedAvailable(UUID cvId, UUID candidateProfileId);
    Map<UUID, ApplicationCv> findByIds(Collection<UUID> cvIds);

    record ApplicationCv(UUID id, UUID candidateProfileId, String originalFilename,
                         String mimeType, long sizeBytes) {}
}
