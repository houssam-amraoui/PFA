package com.recruitai.matching.service;

import com.recruitai.cv.api.CandidateAnalysisAdopted;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class CandidateAnalysisAdoptedListener {
    private final MatchRecalculationDispatcher dispatcher;
    CandidateAnalysisAdoptedListener(MatchRecalculationDispatcher dispatcher) { this.dispatcher = dispatcher; }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void adopted(CandidateAnalysisAdopted event) {
        try { dispatcher.candidate(event.profileId()); }
        catch (TaskRejectedException ignored) { }
    }
}
