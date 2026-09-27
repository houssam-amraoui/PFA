package com.recruitai.matching.service;

import com.recruitai.matching.config.EmbeddingProperties;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.job.api.JobEmbeddingAccess;
import java.util.UUID;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class EmbeddingReconciliationService {
    private final CandidateAnalysisProfileAccess candidates;
    private final JobEmbeddingAccess jobs;
    private final CandidateEmbeddingStateService candidateStates;
    private final JobEmbeddingStateService jobStates;
    private final CandidateEmbeddingDispatcher candidateDispatcher;
    private final JobEmbeddingDispatcher jobDispatcher;
    private final EmbeddingProperties properties;
    private int candidatePage;
    private int jobPage;

    EmbeddingReconciliationService(CandidateAnalysisProfileAccess candidates, JobEmbeddingAccess jobs,
            CandidateEmbeddingStateService candidateStates, JobEmbeddingStateService jobStates,
            CandidateEmbeddingDispatcher candidateDispatcher, JobEmbeddingDispatcher jobDispatcher,
            EmbeddingProperties properties) {
        this.candidates = candidates; this.jobs = jobs; this.candidateStates = candidateStates;
        this.jobStates = jobStates; this.candidateDispatcher = candidateDispatcher;
        this.jobDispatcher = jobDispatcher; this.properties = properties;
    }

    @Scheduled(initialDelayString = "${recruitai.ai.embedding.reconciliation-initial-delay:15s}",
            fixedDelayString = "${recruitai.ai.embedding.reconciliation-delay:30s}")
    public void reconcile() {
        reconcileCandidates();
        reconcileJobs();
    }

    private void reconcileCandidates() {
        var page = candidates.findEmbeddingSources(candidatePage, properties.getReconciliationBatchSize());
        candidatePage = page.hasNext() ? candidatePage + 1 : 0;
        page.items().forEach(source -> candidateStates.reconcile(source).ifPresent(this::dispatchCandidate));
    }

    private void reconcileJobs() {
        var page = jobs.findEmbeddingSources(jobPage, properties.getReconciliationBatchSize());
        jobPage = page.hasNext() ? jobPage + 1 : 0;
        page.items().forEach(source -> jobStates.reconcile(source).ifPresent(this::dispatchJob));
    }

    private void dispatchCandidate(UUID id) {
        try { candidateDispatcher.dispatch(id); }
        catch (TaskRejectedException ignored) { /* PENDING state is durable. */ }
    }

    private void dispatchJob(UUID id) {
        try { jobDispatcher.dispatch(id); }
        catch (TaskRejectedException ignored) { /* PENDING state is durable. */ }
    }
}
