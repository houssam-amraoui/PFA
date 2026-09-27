package com.recruitai.cv.service;

import com.recruitai.cv.config.AnalysisProperties;
import com.recruitai.cv.entity.CvAnalysis;
import com.recruitai.cv.entity.CvDocument;
import com.recruitai.cv.repository.CvAnalysisRepository;
import com.recruitai.cv.repository.CvDocumentRepository;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvAnalysisStateServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-24T12:00:00Z");
    @Mock CvAnalysisRepository analyses;
    @Mock CvDocumentRepository documents;
    @Mock EntityManager entityManager;
    private CvAnalysisStateService service;
    private CvAnalysis analysis;
    private CvDocument document;

    @BeforeEach
    void setUp() {
        UUID profileId = UUID.randomUUID();
        document = new CvDocument(profileId, "resume.pdf", "stored.pdf", "stored.pdf",
                "application/pdf", 100, NOW);
        analysis = new CvAnalysis(document.id(), profileId, 1, 0, NOW);
        AnalysisProperties properties = new AnalysisProperties();
        service = new CvAnalysisStateService(analyses, documents, properties,
                Clock.fixed(NOW, ZoneOffset.UTC), entityManager);
    }

    @Test
    void onlyFirstWorkerCanClaimPendingAttempt() {
        when(analyses.findById(analysis.id())).thenReturn(Optional.of(analysis));
        when(documents.lockById(document.id())).thenReturn(Optional.of(document));
        when(analyses.saveAndFlush(analysis)).thenReturn(analysis);

        var first = service.claim(analysis.id());
        var duplicate = service.claim(analysis.id());

        assertThat(first).isPresent();
        assertThat(duplicate).isEmpty();
        assertThat(analysis.status().name()).isEqualTo("PROCESSING");
        assertThat(analysis.workerClaim()).isEqualTo(first.orElseThrow().claimId());
        assertThat(analysis.leaseExpiresAt()).isEqualTo(NOW.plusSeconds(300));
    }

    @Test
    void staleClaimCannotCompleteAndActiveClaimCanFailSafely() {
        when(analyses.findById(analysis.id())).thenReturn(Optional.of(analysis));
        when(documents.lockById(document.id())).thenReturn(Optional.of(document));
        when(analyses.saveAndFlush(analysis)).thenReturn(analysis);
        var active = service.claim(analysis.id()).orElseThrow();
        var stale = new CvAnalysisStateService.AnalysisWorkClaim(analysis.id(), UUID.randomUUID(),
                "stored.pdf", "application/pdf");

        assertThat(service.complete(stale, "private text", "{}", "provider", "model")).isFalse();
        assertThat(service.fail(active, null, "PROVIDER_UNAVAILABLE",
                "The AI provider is temporarily unavailable. Try again later.")).isTrue();
        assertThat(analysis.status().name()).isEqualTo("FAILED");
        assertThat(analysis.errorCode()).isEqualTo("PROVIDER_UNAVAILABLE");
        assertThat(analysis.workerClaim()).isNull();
    }

    @Test
    void reconciliationRequeuesExpiredLeaseThenStopsAtRetryLimit() {
        AnalysisProperties properties = new AnalysisProperties();
        properties.setReconciliationMaxRetries(1);
        service = new CvAnalysisStateService(analyses, documents, properties,
                Clock.fixed(NOW, ZoneOffset.UTC), entityManager);
        analysis.start(UUID.randomUUID(), NOW.minusSeconds(600), NOW.minusSeconds(1));
        when(analyses.findById(analysis.id())).thenReturn(Optional.of(analysis));
        when(documents.lockById(document.id())).thenReturn(Optional.of(document));
        when(analyses.saveAndFlush(analysis)).thenReturn(analysis);

        assertThat(service.reconcile(analysis.id()))
                .isEqualTo(CvAnalysisStateService.ReconciliationOutcome.PENDING);
        assertThat(analysis.retryCount()).isEqualTo(1);
        assertThat(analysis.status().name()).isEqualTo("PENDING");

        analysis.start(UUID.randomUUID(), NOW.minusSeconds(600), NOW.minusSeconds(1));
        assertThat(service.reconcile(analysis.id()))
                .isEqualTo(CvAnalysisStateService.ReconciliationOutcome.FAILED);
        assertThat(analysis.status().name()).isEqualTo("FAILED");
        assertThat(analysis.errorCode()).isEqualTo("PROCESSING_INTERRUPTED");
        assertThat(analysis.workerClaim()).isNull();
    }
}
