package com.recruitai.cv.service;

import com.recruitai.candidate.api.CandidateProfileCvAccess;
import com.recruitai.cv.dto.CvDtos.PrimaryRequest;
import com.recruitai.cv.entity.CvDocument;
import com.recruitai.cv.repository.CvDocumentRepository;
import com.recruitai.cv.repository.CvAnalysisRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

@ExtendWith(MockitoExtension.class)
class CvDocumentServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-24T12:00:00Z");
    @Mock CvDocumentRepository documents;
    @Mock CvAnalysisRepository analyses;
    @Mock CandidateProfileCvAccess profiles;
    @Mock CvFileStorage storage;
    @Mock CvMetadataDeletion metadataDeletion;
    private CvDocumentService service;
    private UUID userId;
    private UUID profileId;

    @BeforeEach
    void setUp() {
        service = new CvDocumentService(documents, analyses, profiles, storage, metadataDeletion,
                Clock.fixed(NOW, ZoneOffset.UTC));
        userId = UUID.randomUUID(); profileId = UUID.randomUUID();
    }

    @Test
    void locksProfileBeforeCvAndSelectsExactlyOnePrimary() {
        CvDocument cv = new CvDocument(profileId, "resume.pdf", "stored.pdf", "stored.pdf",
                "application/pdf", 10, NOW.minusSeconds(60));
        when(profiles.lockOwned(userId, "CANDIDATE", 3))
                .thenReturn(new CandidateProfileCvAccess.CandidateProfileReference(profileId, userId, 3));
        when(documents.lockOwned(cv.id(), profileId)).thenReturn(Optional.of(cv));
        when(documents.saveAndFlush(cv)).thenReturn(cv);
        when(profiles.requireOwned(userId, "CANDIDATE"))
                .thenReturn(new CandidateProfileCvAccess.CandidateProfileReference(profileId, userId, 4));

        var result = service.selectPrimary(cv.id(), userId, "CANDIDATE", new PrimaryRequest(true, 0L, 3L));

        assertThat(result.cv().primary()).isTrue();
        assertThat(result.profileVersion()).isEqualTo(4);
        verify(documents).clearOtherPrimary(profileId, cv.id());
        verify(profiles).primaryCvChanged(profileId, NOW);
        InOrder locks = inOrder(profiles, documents);
        locks.verify(profiles).lockOwned(userId, "CANDIDATE", 3);
        locks.verify(documents).lockOwned(cv.id(), profileId);
    }

    @Test
    void storesInitialPendingAnalysisInUploadTransaction() {
        var file = new CvUploadValidator.ValidatedCvFile("resume.pdf", "pdf", "application/pdf",
                "%PDF-test".getBytes());
        var stored = new CvFileStorage.StoredFile("stored.pdf", "stored.pdf");
        when(documents.saveAndFlush(any(CvDocument.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(analyses.saveAndFlush(any(com.recruitai.cv.entity.CvAnalysis.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.persistUpload(profileId, 7, file, stored);

        assertThat(result.latestAnalysis().status()).isEqualTo("PENDING");
        assertThat(result.latestAnalysis().attempt()).isEqualTo(1);
        assertThat(result.latestAnalysis().startedAt()).isNull();
    }
}
