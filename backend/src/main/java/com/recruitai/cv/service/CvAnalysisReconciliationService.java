package com.recruitai.cv.service;

import com.recruitai.cv.config.AnalysisProperties;
import com.recruitai.cv.repository.CvAnalysisRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class CvAnalysisReconciliationService {
    private final CvAnalysisRepository analyses;
    private final CvAnalysisStateService states;
    private final CvAnalysisDispatcher dispatcher;
    private final AnalysisProperties properties;
    private final Clock clock;

    CvAnalysisReconciliationService(CvAnalysisRepository analyses, CvAnalysisStateService states,
            CvAnalysisDispatcher dispatcher, AnalysisProperties properties, Clock clock) {
        this.analyses = analyses; this.states = states; this.dispatcher = dispatcher;
        this.properties = properties; this.clock = clock;
    }

    @Scheduled(initialDelayString = "${recruitai.ai.analysis.reconciliation-initial-delay:10s}",
            fixedDelayString = "${recruitai.ai.analysis.reconciliation-delay:30s}")
    public void reconcile() {
        for (UUID id : analyses.findRecoverableIds(clock.instant(),
                PageRequest.of(0, properties.getReconciliationBatchSize()))) {
            if (states.reconcile(id) == CvAnalysisStateService.ReconciliationOutcome.PENDING) dispatch(id);
        }
    }

    private void dispatch(UUID id) {
        try { dispatcher.dispatch(id); }
        catch (TaskRejectedException ignored) { /* Persisted PENDING work remains recoverable. */ }
    }
}
