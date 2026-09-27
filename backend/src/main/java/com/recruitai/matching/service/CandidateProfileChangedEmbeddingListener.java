package com.recruitai.matching.service;

import com.recruitai.candidate.api.CandidateProfileChanged;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class CandidateProfileChangedEmbeddingListener {
    private final CandidateEmbeddingStateService states; private final CandidateEmbeddingDispatcher dispatcher;
    CandidateProfileChangedEmbeddingListener(CandidateEmbeddingStateService states, CandidateEmbeddingDispatcher dispatcher) {
        this.states = states; this.dispatcher = dispatcher;
    }
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void prepare(CandidateProfileChanged event) { states.prepare(event); }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void dispatch(CandidateProfileChanged event) {
        states.pendingId(event).ifPresent(id -> { try { dispatcher.dispatch(id); } catch (TaskRejectedException ignored) { } });
    }
}
