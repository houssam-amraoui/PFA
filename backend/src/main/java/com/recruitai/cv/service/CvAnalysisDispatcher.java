package com.recruitai.cv.service;

import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
class CvAnalysisDispatcher {
    private static final Logger LOG = LoggerFactory.getLogger(CvAnalysisDispatcher.class);
    private final CvAnalysisProcessor processor;

    CvAnalysisDispatcher(CvAnalysisProcessor processor) { this.processor = processor; }

    @Async("cvAnalysisExecutor")
    public void dispatch(UUID analysisId) {
        try { processor.process(analysisId); }
        catch (RuntimeException ignored) {
            LOG.warn("CV analysis worker stopped before completing analysisId={}", analysisId);
        }
    }
}
