package com.recruitai.matching.service;

import com.recruitai.ai.api.AiEmbeddingProvider;
import com.recruitai.ai.api.AiProviderException;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.matching.service.CandidateEmbeddingStateService.WorkClaim;
import java.util.Arrays;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
class CandidateEmbeddingProcessor {
    private final CandidateEmbeddingStateService states;
    private final CandidateAnalysisProfileAccess profiles;
    private final CandidateEmbeddingInput inputs;
    private final AiEmbeddingProvider provider;
    private final MatchRecalculationDispatcher matches;

    CandidateEmbeddingProcessor(CandidateEmbeddingStateService states, CandidateAnalysisProfileAccess profiles,
            CandidateEmbeddingInput inputs, AiEmbeddingProvider provider, MatchRecalculationDispatcher matches) {
        this.states = states; this.profiles = profiles; this.inputs = inputs; this.provider = provider; this.matches = matches;
    }

    void process(UUID embeddingId) {
        var claimed = states.claim(embeddingId);
        if (claimed.isEmpty()) return;
        WorkClaim work = claimed.get();
        try {
            var source = profiles.requireEmbeddingSource(work.profileId(), work.analysisId(), work.sourceRevision());
            var input = inputs.render(source);
            if (!Arrays.equals(input.hash(), work.inputHash())) {
                states.fail(work, "STALE_EMBEDDING_INPUT"); return;
            }
            if (states.complete(work, provider.embed(input.value()))) matches.candidate(work.profileId());
        } catch (AiProviderException exception) {
            states.fail(work, exception.code());
        } catch (RuntimeException exception) {
            states.fail(work, "EMBEDDING_GENERATION_FAILED");
        }
    }
}
