package com.recruitai.matching.service;

import com.recruitai.matching.config.MatchScoringProperties;
import com.recruitai.matching.entity.EmbeddingStatus;
import com.recruitai.matching.repository.CandidateEmbeddingRepository;
import com.recruitai.matching.repository.JobEmbeddingRepository;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class MatchRecalculationStateService {
    private final CandidateEmbeddingRepository candidates; private final JobEmbeddingRepository jobs;
    private final MatchScoringProperties scoring; private final Clock clock;
    MatchRecalculationStateService(CandidateEmbeddingRepository candidates, JobEmbeddingRepository jobs,
            MatchScoringProperties scoring, Clock clock) {
        this.candidates=candidates;this.jobs=jobs;this.scoring=scoring;this.clock=clock;
    }
    @Transactional
    void candidate(UUID id, boolean started, String error) {
        candidates.lockByProfileId(id).filter(value->value.status()==EmbeddingStatus.READY).ifPresent(value->{
            if(started)value.matchingStarted(clock.instant());else if(error==null)value.matchingCompleted(scoring.getVersion(),clock.instant());
            else value.matchingFailed(error,clock.instant());candidates.save(value);
        });
    }
    @Transactional
    void job(UUID id, boolean started, String error) {
        jobs.lockByJobId(id).filter(value->value.status()==EmbeddingStatus.READY).ifPresent(value->{
            if(started)value.matchingStarted(clock.instant());else if(error==null)value.matchingCompleted(scoring.getVersion(),clock.instant());
            else value.matchingFailed(error,clock.instant());jobs.save(value);
        });
    }
}
