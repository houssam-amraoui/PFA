package com.recruitai.matching.service;

import com.recruitai.ai.api.AiEmbeddingProvider;
import com.recruitai.ai.api.AiProviderException;
import com.recruitai.job.api.JobEmbeddingAccess;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
class JobEmbeddingProcessor {
    private final JobEmbeddingStateService states;
    private final JobEmbeddingAccess jobs;
    private final JobEmbeddingInput inputs;
    private final AiEmbeddingProvider provider;
    private final MatchRecalculationDispatcher matches;

    JobEmbeddingProcessor(JobEmbeddingStateService states, JobEmbeddingAccess jobs,
            JobEmbeddingInput inputs, AiEmbeddingProvider provider, MatchRecalculationDispatcher matches) {
        this.states = states; this.jobs = jobs; this.inputs = inputs; this.provider = provider; this.matches = matches;
    }

    void process(UUID embeddingId) {
        var claimed = states.claim(embeddingId); if (claimed.isEmpty()) return;
        var work = claimed.get();
        try {
            var source = jobs.requireEmbeddingSource(work.jobId(), work.sourceRevision());
            var input = inputs.render(source);
            if (!Arrays.equals(input.hash(), work.inputHash())) {
                states.fail(work, "STALE_EMBEDDING_INPUT"); return;
            }
            if (states.complete(work, provider.embed(input.value()))) matches.job(work.jobId());
        } catch (AiProviderException exception) {
            states.fail(work, exception.code());
        } catch (RuntimeException exception) {
            states.fail(work, "EMBEDDING_GENERATION_FAILED");
        }
    }
}
