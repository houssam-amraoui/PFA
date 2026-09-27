package com.recruitai.cv.service;

import com.recruitai.cv.config.AnalysisProperties;
import com.recruitai.cv.entity.CvAnalysis;
import com.recruitai.cv.entity.CvAnalysisStatus;
import com.recruitai.cv.repository.CvAnalysisRepository;
import com.recruitai.cv.repository.CvDocumentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CvAnalysisStateService {
    private final CvAnalysisRepository analyses;
    private final CvDocumentRepository documents;
    private final AnalysisProperties properties;
    private final Clock clock;
    private final EntityManager entityManager;

    CvAnalysisStateService(CvAnalysisRepository analyses, CvDocumentRepository documents,
            AnalysisProperties properties, Clock clock, EntityManager entityManager) {
        this.analyses = analyses;
        this.documents = documents;
        this.properties = properties;
        this.clock = clock;
        this.entityManager = entityManager;
    }

    @Transactional
    Optional<AnalysisWorkClaim> claim(UUID analysisId) {
        CvAnalysis snapshot = analyses.findById(analysisId).orElse(null);
        if (snapshot == null || snapshot.status() != CvAnalysisStatus.PENDING) return Optional.empty();
        var document = documents.lockById(snapshot.cvDocumentId()).orElse(null);
        if (document == null || document.deletionPendingAt() != null) return Optional.empty();
        entityManager.refresh(snapshot, LockModeType.PESSIMISTIC_WRITE);
        if (snapshot.status() != CvAnalysisStatus.PENDING) return Optional.empty();
        UUID claim = UUID.randomUUID();
        Instant now = clock.instant();
        snapshot.start(claim, now, now.plus(properties.getLeaseDuration()));
        analyses.saveAndFlush(snapshot);
        return Optional.of(new AnalysisWorkClaim(snapshot.id(), claim, document.storageKey(), document.mimeType()));
    }

    @Transactional
    boolean complete(AnalysisWorkClaim work, String extractedText, String resultJson,
            String provider, String model) {
        return update(work, analysis -> analysis.complete(work.claimId(), extractedText, resultJson,
                provider, model, clock.instant()));
    }

    @Transactional
    boolean fail(AnalysisWorkClaim work, String extractedText, String code, String message) {
        return update(work, analysis -> analysis.fail(work.claimId(), extractedText, code, message, clock.instant()));
    }

    @Transactional
    ReconciliationOutcome reconcile(UUID analysisId) {
        CvAnalysis snapshot = analyses.findById(analysisId).orElse(null);
        if (snapshot == null) return ReconciliationOutcome.SKIPPED;
        var document = documents.lockById(snapshot.cvDocumentId()).orElse(null);
        if (document == null || document.deletionPendingAt() != null) return ReconciliationOutcome.SKIPPED;
        entityManager.refresh(snapshot, LockModeType.PESSIMISTIC_WRITE);
        if (snapshot.status() == CvAnalysisStatus.PENDING) return ReconciliationOutcome.PENDING;
        if (snapshot.status() != CvAnalysisStatus.PROCESSING
                || snapshot.leaseExpiresAt() == null || snapshot.leaseExpiresAt().isAfter(clock.instant()))
            return ReconciliationOutcome.SKIPPED;
        boolean requeued = snapshot.recoverExpired(clock.instant(), properties.getReconciliationMaxRetries());
        analyses.saveAndFlush(snapshot);
        return requeued ? ReconciliationOutcome.PENDING : ReconciliationOutcome.FAILED;
    }

    private boolean update(AnalysisWorkClaim work, java.util.function.Consumer<CvAnalysis> mutation) {
        CvAnalysis snapshot = analyses.findById(work.analysisId()).orElse(null);
        if (snapshot == null) return false;
        var document = documents.lockById(snapshot.cvDocumentId()).orElse(null);
        if (document == null || document.deletionPendingAt() != null) return false;
        entityManager.refresh(snapshot, LockModeType.PESSIMISTIC_WRITE);
        if (!snapshot.belongsToClaim(work.claimId())) return false;
        mutation.accept(snapshot);
        analyses.saveAndFlush(snapshot);
        return true;
    }

    record AnalysisWorkClaim(UUID analysisId, UUID claimId, String storageKey, String mimeType) {
        @Override public String toString() {
            return "AnalysisWorkClaim[analysisId=" + analysisId + ", claimId=" + claimId + ", storageKey=<redacted>]";
        }
    }
    enum ReconciliationOutcome { PENDING, FAILED, SKIPPED }
}
