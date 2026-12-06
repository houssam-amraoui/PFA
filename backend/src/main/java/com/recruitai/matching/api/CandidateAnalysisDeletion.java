package com.recruitai.matching.api;

import java.util.UUID;

/** Removes derived matching data before an adopted CV analysis is deleted. */
public interface CandidateAnalysisDeletion {
    void deleteDerivedData(UUID candidateProfileId, UUID sourceAnalysisId);
}
