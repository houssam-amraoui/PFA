package com.recruitai.matching.service;
import java.util.UUID;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
@Component
class MatchRecalculationDispatcher {
    private final MatchRecalculationService service;
    MatchRecalculationDispatcher(MatchRecalculationService service) { this.service = service; }
    @Async("cvAnalysisExecutor") public void candidate(UUID profileId) { service.recalculateCandidate(profileId); }
    @Async("cvAnalysisExecutor") public void job(UUID jobId) { service.recalculateJob(jobId); }
}
