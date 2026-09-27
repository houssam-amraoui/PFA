package com.recruitai.matching.service;

import com.recruitai.cv.api.CandidateAnalysisAdopted;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class CandidateAnalysisAdoptedListener {
    private final CandidateEmbeddingStateService states;
    private final CandidateEmbeddingDispatcher dispatcher;
    CandidateAnalysisAdoptedListener(CandidateEmbeddingStateService states, CandidateEmbeddingDispatcher dispatcher) {
        this.states = states; this.dispatcher = dispatcher;
    }
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void persistTarget(CandidateAnalysisAdopted event) {
        states.prepare(event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void adopted(CandidateAnalysisAdopted event) {
        states.pendingId(event).ifPresent(id -> {
            try { dispatcher.dispatch(id); }
            catch (TaskRejectedException ignored) { /* Persisted PENDING work remains recoverable. */ }
        });
    }
}
