package com.recruitai.matching.service;

import java.util.UUID;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
class CandidateEmbeddingDispatcher {
    private final CandidateEmbeddingProcessor processor;
    CandidateEmbeddingDispatcher(CandidateEmbeddingProcessor processor) { this.processor = processor; }
    @Async("cvAnalysisExecutor") public void dispatch(UUID embeddingId) { processor.process(embeddingId); }
}
