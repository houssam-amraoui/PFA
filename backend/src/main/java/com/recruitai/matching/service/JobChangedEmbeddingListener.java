package com.recruitai.matching.service;

import com.recruitai.job.api.JobChanged;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class JobChangedEmbeddingListener {
    private final JobEmbeddingStateService states;
    private final JobEmbeddingDispatcher dispatcher;
    JobChangedEmbeddingListener(JobEmbeddingStateService states, JobEmbeddingDispatcher dispatcher) {
        this.states = states; this.dispatcher = dispatcher;
    }
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void persistTarget(JobChanged event) { states.prepare(event); }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void changed(JobChanged event) {
        states.pendingId(event).ifPresent(id -> {
            try { dispatcher.dispatch(id); }
            catch (TaskRejectedException ignored) { /* Persisted PENDING work remains recoverable. */ }
        });
    }
}
