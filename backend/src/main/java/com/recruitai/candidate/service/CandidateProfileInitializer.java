package com.recruitai.candidate.service;

import com.recruitai.candidate.entity.CandidateProfile;
import com.recruitai.candidate.repository.CandidateProfileRepository;
import com.recruitai.user.api.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;

@Component
public class CandidateProfileInitializer {
    private final CandidateProfileRepository profiles;
    public CandidateProfileInitializer(CandidateProfileRepository profiles) { this.profiles = profiles; }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void initialize(UserCreated event) {
        if (event.role() == UserRole.CANDIDATE && profiles.findByUserId(event.userId()).isEmpty())
            profiles.save(new CandidateProfile(event.userId(), event.occurredAt()));
    }
}
