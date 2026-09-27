package com.recruitai.cv.service;

import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.cv.api.CandidateAnalysisAdopted;
import com.recruitai.cv.dto.CvAnalysisResult;
import com.recruitai.cv.entity.CvAnalysis;
import com.recruitai.cv.entity.CvDocument;
import com.recruitai.cv.repository.CvAnalysisRepository;
import com.recruitai.cv.repository.CvDocumentRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvInitialAnalysisImporterTest {
    private static final Instant NOW = Instant.parse("2026-09-24T12:00:00Z");
    @Mock CvAnalysisRepository analyses;
    @Mock CvDocumentRepository documents;
    @Mock CandidateAnalysisProfileAccess profiles;
    @Mock ApplicationEventPublisher events;

    @Test
    void initializesOnlyThroughCandidateContractAndPublishesEmbeddingWork() {
        UUID profileId = UUID.randomUUID();
        CvDocument document = new CvDocument(profileId, "resume.pdf", "stored.pdf", "stored.pdf",
                "application/pdf", 10, NOW.minusSeconds(60));
        CvAnalysis analysis = new CvAnalysis(document.id(), profileId, 1, 0, NOW.minusSeconds(30));
        UUID claim = UUID.randomUUID();
        analysis.start(claim, NOW.minusSeconds(20), NOW.plusSeconds(60));
        analysis.complete(claim, "text", "{}", "provider", "model", NOW.minusSeconds(10));
        CvAnalysisResult result = new CvAnalysisResult("Engineer", "Summary", null,
                List.of("Java"), List.of(), List.of(), List.of(), List.of());
        when(analyses.findById(analysis.id())).thenReturn(Optional.of(analysis));
        when(profiles.tryAdoptInitialAnalysis(eq(profileId), eq(0L), eq(analysis.id()), any(), eq(NOW)))
                .thenReturn(Optional.of(new CandidateAnalysisProfileAccess.InitialAdoption(2, 1)));
        when(documents.lockById(document.id())).thenReturn(Optional.of(document));
        when(analyses.lockById(analysis.id())).thenReturn(Optional.of(analysis));
        CvInitialAnalysisImporter importer = new CvInitialAnalysisImporter(analyses, documents, profiles,
                events, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(importer.importIfEligible(analysis.id(), result)).isTrue();

        assertThat(analysis.importedProfileVersion()).isEqualTo(2);
        ArgumentCaptor<CandidateAnalysisAdopted> event = ArgumentCaptor.forClass(CandidateAnalysisAdopted.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().profileRevision()).isEqualTo(1);
    }
}
