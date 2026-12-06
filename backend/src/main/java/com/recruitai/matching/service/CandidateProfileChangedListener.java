package com.recruitai.matching.service;

import com.recruitai.candidate.api.CandidateProfileChanged;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class CandidateProfileChangedListener {
    private final MatchRecalculationDispatcher dispatcher;
    CandidateProfileChangedListener(MatchRecalculationDispatcher dispatcher) { this.dispatcher = dispatcher; }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void changed(CandidateProfileChanged event) {
        try { dispatcher.candidate(event.profileId()); }
        catch (TaskRejectedException ignored) { }
    }
}
