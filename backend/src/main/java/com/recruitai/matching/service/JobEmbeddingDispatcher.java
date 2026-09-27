package com.recruitai.matching.service;

import java.util.UUID;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
class JobEmbeddingDispatcher {
    private final JobEmbeddingProcessor processor;
    JobEmbeddingDispatcher(JobEmbeddingProcessor processor) { this.processor = processor; }
    @Async("cvAnalysisExecutor") public void dispatch(UUID embeddingId) { processor.process(embeddingId); }
}
