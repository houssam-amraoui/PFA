package com.recruitai.cv.service;

import com.recruitai.cv.api.CvAnalysisProvenance;
import com.recruitai.cv.repository.CvAnalysisRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JpaCvAnalysisProvenance implements CvAnalysisProvenance {
    private final CvAnalysisRepository analyses;
    public JpaCvAnalysisProvenance(CvAnalysisRepository analyses) { this.analyses = analyses; }
    @Override @Transactional(readOnly = true)
    public Optional<UUID> findSourceCvId(UUID analysisId, UUID candidateProfileId) {
        return analyses.findById(analysisId).filter(value -> value.candidateProfileId().equals(candidateProfileId))
                .map(value -> value.cvDocumentId());
    }
}
