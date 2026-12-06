package com.recruitai.access.service;

import com.recruitai.application.api.ApplicationCvAccess;
import com.recruitai.candidate.api.CandidateProfileCvAccess;
import com.recruitai.cv.api.CvDocumentOperations;
import com.recruitai.matching.api.CandidateAnalysisDeletion;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CvDeletionCoordinatorTest {
    @Test
    void detachesAdoptedAnalysisAndDerivedMatchingDataBeforeCleanup() {
        CvDocumentOperations cvs = mock(CvDocumentOperations.class);
        ApplicationCvAccess applications = mock(ApplicationCvAccess.class);
        CandidateProfileCvAccess profiles = mock(CandidateProfileCvAccess.class);
        CandidateAnalysisDeletion matching = mock(CandidateAnalysisDeletion.class);
        Instant now = Instant.parse("2026-09-27T18:00:00Z");
        UUID cvId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        UUID analysisId = UUID.randomUUID();
        when(cvs.markOwnedDeletion(cvId, userId, "CANDIDATE", 4, false)).thenReturn(
                new CvDocumentOperations.CvDeletion(cvId, "PENDING", now, profileId, analysisId));

        new CvDeletionCoordinator(cvs, applications, profiles, matching,
                Clock.fixed(now, ZoneOffset.UTC)).markAndDetach(cvId, userId, "CANDIDATE", 4);

        var order = inOrder(cvs, profiles, matching);
        order.verify(cvs).markOwnedDeletion(cvId, userId, "CANDIDATE", 4, false);
        order.verify(profiles).detachSourceAnalysis(profileId, analysisId, now);
        order.verify(matching).deleteDerivedData(profileId, analysisId);
    }
}
