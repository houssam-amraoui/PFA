package com.recruitai.matching.service;

import com.recruitai.job.api.JobChanged;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class JobChangedListener {
    private final MatchRecalculationDispatcher dispatcher;
    JobChangedListener(MatchRecalculationDispatcher dispatcher) { this.dispatcher = dispatcher; }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void changed(JobChanged event) {
        try { dispatcher.job(event.jobId()); }
        catch (TaskRejectedException ignored) { }
    }
}
