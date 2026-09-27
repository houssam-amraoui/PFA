package com.recruitai.cv.api;

import java.util.Optional;
import java.util.UUID;

public interface CvAnalysisProvenance {
    Optional<UUID> findSourceCvId(UUID analysisId, UUID candidateProfileId);
}
