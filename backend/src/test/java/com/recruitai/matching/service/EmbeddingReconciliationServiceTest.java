package com.recruitai.matching.service;

import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.job.api.JobEmbeddingAccess;
import com.recruitai.matching.config.EmbeddingProperties;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmbeddingReconciliationServiceTest {
    @Mock CandidateAnalysisProfileAccess candidates;
    @Mock JobEmbeddingAccess jobs;
    @Mock CandidateEmbeddingStateService candidateStates;
    @Mock JobEmbeddingStateService jobStates;
    @Mock CandidateEmbeddingDispatcher candidateDispatcher;
    @Mock JobEmbeddingDispatcher jobDispatcher;

    @Test
    void scansCanonicalSourcesSoMissingAndIncompatibleRowsArePrepared() {
        var candidate = new CandidateAnalysisProfileAccess.EmbeddingSource(UUID.randomUUID(), UUID.randomUUID(), 2,
                new CandidateAnalysisProfileAccess.ProfessionalData("Engineer", null, null, null,
                        List.of(), List.of(), List.of(), List.of(), List.of()));
        var job = new JobEmbeddingAccess.EmbeddingSource(UUID.randomUUID(), 3, "Engineer", "Build APIs",
                null, "MA", null, null, null, null, null, List.of(), List.of());
        UUID candidateEmbedding = UUID.randomUUID(); UUID jobEmbedding = UUID.randomUUID();
        when(candidates.findEmbeddingSources(0, 20)).thenReturn(
                new CandidateAnalysisProfileAccess.EmbeddingSourcePage(List.of(candidate), false));
        when(jobs.findEmbeddingSources(0, 20)).thenReturn(
                new JobEmbeddingAccess.EmbeddingSourcePage(List.of(job), false));
        when(candidateStates.reconcile(candidate)).thenReturn(Optional.of(candidateEmbedding));
        when(jobStates.reconcile(job)).thenReturn(Optional.of(jobEmbedding));
        var service = new EmbeddingReconciliationService(candidates, jobs, candidateStates, jobStates,
                candidateDispatcher, jobDispatcher, new EmbeddingProperties());

        service.reconcile();

        verify(candidateDispatcher).dispatch(candidateEmbedding);
        verify(jobDispatcher).dispatch(jobEmbedding);
    }
}
