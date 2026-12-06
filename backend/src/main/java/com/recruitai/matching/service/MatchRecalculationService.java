package com.recruitai.matching.service;

import com.recruitai.candidate.api.CandidateMatchingAccess;
import com.recruitai.job.api.JobMatchingAccess;
import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class MatchRecalculationService {
    private static final Logger log = LoggerFactory.getLogger(MatchRecalculationService.class);
    private static final int BATCH_SIZE = 50;
    private final CandidateMatchingAccess candidates; private final JobMatchingAccess jobs;
    private final MatchPairCalculator calculator; private final Clock clock;
    MatchRecalculationService(CandidateMatchingAccess candidates, JobMatchingAccess jobs,
            MatchPairCalculator calculator, Clock clock) {
        this.candidates = candidates; this.jobs = jobs; this.calculator = calculator; this.clock = clock;
    }
    void recalculateCandidate(UUID profileId) {
        var candidate = candidates.findById(profileId).orElse(null);
        if (candidate == null || candidate.sourceAnalysisId() == null) return;
        try {
            int page = 0; boolean more;
            do { var batch = jobs.findEligible(clock.instant(), page++, BATCH_SIZE);
                batch.items().forEach(job -> calculator.calculate(candidate, job)); more = batch.hasNext();
            } while (more);
        } catch (RuntimeException failure) {
            log.warn("Candidate match recalculation failed for profile {}", profileId);
        }
    }
    void recalculateJob(UUID jobId) {
        var job = jobs.findEligible(jobId, clock.instant()).orElse(null); if (job == null) return;
        try {
            int page = 0; boolean more;
            do { var batch = candidates.findAnalyzed(page++, BATCH_SIZE);
                batch.items().stream().filter(item -> item.accountEnabled()).forEach(candidate -> calculator.calculate(candidate, job));
                more = batch.hasNext();
            } while (more);
        } catch (RuntimeException failure) {
            log.warn("Job match recalculation failed for job {}", jobId);
        }
    }
}
