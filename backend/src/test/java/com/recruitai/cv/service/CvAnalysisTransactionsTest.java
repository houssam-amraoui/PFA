package com.recruitai.cv.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.candidate.api.CandidateProfileCvAccess;
import com.recruitai.cv.api.CandidateAnalysisAdopted;
import com.recruitai.cv.dto.CvDtos.CorrectionRequest;
import com.recruitai.cv.dto.CvDtos.ProfessionalInput;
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
import org.junit.jupiter.api.BeforeEach;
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
class CvAnalysisTransactionsTest {
    private static final Instant NOW = Instant.parse("2026-09-24T12:00:00Z");
    @Mock CvDocumentRepository documents;
    @Mock CvAnalysisRepository analyses;
    @Mock CandidateProfileCvAccess ownership;
    @Mock CandidateAnalysisProfileAccess candidates;
    @Mock CvAnalysisResultParser parser;
    @Mock ApplicationEventPublisher events;
    private CvAnalysisTransactions transactions;
    private UUID userId;
    private UUID profileId;
    private CvDocument document;

    @BeforeEach
    void setUp() {
        transactions = new CvAnalysisTransactions(documents, analyses, ownership, candidates, parser,
                new ObjectMapper().findAndRegisterModules(), events, Clock.fixed(NOW, ZoneOffset.UTC));
        userId = UUID.randomUUID(); profileId = UUID.randomUUID();
        document = new CvDocument(profileId, "resume.pdf", "stored.pdf", "stored.pdf",
                "application/pdf", 10, NOW.minusSeconds(60));
    }

    @Test
    void manualReanalysisCreatesNextPendingAttemptAfterLockingOwnedResources() {
        CvAnalysis previous = completed(1);
        when(ownership.lockOwned(userId, "CANDIDATE"))
                .thenReturn(new CandidateProfileCvAccess.CandidateProfileReference(profileId, userId, 4));
        when(documents.lockOwned(document.id(), profileId)).thenReturn(Optional.of(document));
        when(analyses.existsByCvDocumentIdAndStatusIn(eq(document.id()), any())).thenReturn(false);
        when(analyses.findFirstByCvDocumentIdOrderByAttemptNumberDesc(document.id())).thenReturn(Optional.of(previous));
        when(analyses.saveAndFlush(any(CvAnalysis.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = transactions.createAttempt(document.id(), userId, "CANDIDATE", 0);

        assertThat(result.attempt()).isEqualTo(2);
        assertThat(result.status()).isEqualTo("PENDING");
    }

    @Test
    void correctionAdoptsOnlyCompletedOwnedAttemptAndRecordsReviewedSnapshot() {
        CvAnalysis analysis = completed(1);
        when(ownership.lockOwned(userId, "CANDIDATE", 4))
                .thenReturn(new CandidateProfileCvAccess.CandidateProfileReference(profileId, userId, 4));
        when(documents.lockOwned(document.id(), profileId)).thenReturn(Optional.of(document));
        when(analyses.findByIdAndCvDocumentId(analysis.id(), document.id())).thenReturn(Optional.of(analysis));
        when(candidates.adoptReviewedAnalysis(eq(profileId), eq(userId), eq("CANDIDATE"), eq(4L),
                eq(analysis.id()), any(), eq(NOW))).thenReturn(new CandidateAnalysisProfileAccess.AdoptionOutcome(null, 9));
        ProfessionalInput input = new ProfessionalInput("Engineer", "Summary", null, null,
                List.of(), List.of(), List.of(), List.of(), List.of());

        transactions.correct(document.id(), userId, "CANDIDATE", new CorrectionRequest(analysis.id(), 4L, input));

        assertThat(analysis.reviewedResult()).contains("Engineer");
        ArgumentCaptor<CandidateAnalysisAdopted> event = ArgumentCaptor.forClass(CandidateAnalysisAdopted.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().profileRevision()).isEqualTo(9);
    }

    private CvAnalysis completed(int attempt) {
        CvAnalysis analysis = new CvAnalysis(document.id(), profileId, attempt, 4, NOW.minusSeconds(30));
        UUID claim = UUID.randomUUID();
        analysis.start(claim, NOW.minusSeconds(20), NOW.plusSeconds(60));
        analysis.complete(claim, "text", "{}", "provider", "model", NOW.minusSeconds(10));
        return analysis;
    }
}
