package com.recruitai.access.service;

import com.recruitai.application.api.ApplicationCvAccess;
import com.recruitai.candidate.api.CandidateProfileCvAccess;
import com.recruitai.cv.api.CvDocumentOperations;
import com.recruitai.cv.api.CvDocumentOperations.CvDeletion;
import com.recruitai.matching.api.CandidateAnalysisDeletion;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CvDeletionCoordinator {
    private final CvDocumentOperations cvs;
    private final ApplicationCvAccess applications;
    private final CandidateProfileCvAccess profiles;
    private final CandidateAnalysisDeletion matching;
    private final Clock clock;

    public CvDeletionCoordinator(CvDocumentOperations cvs, ApplicationCvAccess applications,
            CandidateProfileCvAccess profiles, CandidateAnalysisDeletion matching, Clock clock) {
        this.cvs = cvs;
        this.applications = applications;
        this.profiles = profiles;
        this.matching = matching;
        this.clock = clock;
    }

    @Transactional
    public CvDeletion markAndDetach(UUID cvId, UUID userId, String role, long version) {
        CvDeletion deletion = cvs.markOwnedDeletion(
                cvId, userId, role, version, applications.isCvRetained(cvId));
        if (deletion.sourceAnalysisId() != null) {
            profiles.detachSourceAnalysis(deletion.candidateProfileId(), deletion.sourceAnalysisId(), clock.instant());
            matching.deleteDerivedData(deletion.candidateProfileId(), deletion.sourceAnalysisId());
        }
        return deletion;
    }
}
