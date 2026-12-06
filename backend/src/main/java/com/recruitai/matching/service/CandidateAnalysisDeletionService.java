package com.recruitai.matching.service;

import com.recruitai.matching.api.CandidateAnalysisDeletion;
import com.recruitai.matching.repository.MatchResultRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CandidateAnalysisDeletionService implements CandidateAnalysisDeletion {
    private final MatchResultRepository matches;

    CandidateAnalysisDeletionService(MatchResultRepository matches) {
        this.matches = matches;
    }

    @Override
    @Transactional
    public void deleteDerivedData(UUID candidateProfileId, UUID sourceAnalysisId) {
        matches.deleteByCandidateProfileIdAndSourceAnalysisId(candidateProfileId, sourceAnalysisId);
        matches.flush();
    }
}
