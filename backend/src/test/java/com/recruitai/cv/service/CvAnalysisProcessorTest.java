package com.recruitai.cv.service;

import com.recruitai.ai.api.AiProviderException;
import com.recruitai.cv.dto.CvAnalysisResult;
import com.recruitai.cv.service.CvAnalysisInterpreter.AnalyzedCv;
import com.recruitai.cv.service.CvAnalysisStateService.AnalysisWorkClaim;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CvAnalysisProcessorTest {
    @Mock CvAnalysisStateService states;
    @Mock CvFileStorage storage;
    @Mock CvTextExtractionService extraction;
    @Mock CvAnalysisInterpreter interpreter;
    @Mock CvInitialAnalysisImporter initialImporter;

    @Test
    void persistsValidatedSuccessWithProviderIdentity() {
        UUID analysisId = UUID.randomUUID();
        AnalysisWorkClaim work = work(analysisId);
        CvAnalysisResult result = new CvAnalysisResult("Engineer", null, null,
                List.of("Java"), List.of(), List.of(), List.of(), List.of());
        when(states.claim(analysisId)).thenReturn(Optional.of(work));
        when(storage.load("stored.pdf")).thenReturn(new ByteArrayResource("pdf".getBytes()));
        when(extraction.extract("application/pdf", "pdf".getBytes())).thenReturn("private CV text");
        when(interpreter.analyze("private CV text")).thenReturn(new AnalyzedCv(result,
                new com.recruitai.ai.api.AiProviderIdentity("lm-studio", "local-model")));
        when(interpreter.json(result)).thenReturn("{\"suggestedJobTitle\":\"Engineer\"}");
        when(states.complete(work, "private CV text", "{\"suggestedJobTitle\":\"Engineer\"}",
                "lm-studio", "local-model")).thenReturn(true);

        processor().process(analysisId);

        verify(states).complete(work, "private CV text", "{\"suggestedJobTitle\":\"Engineer\"}",
                "lm-studio", "local-model");
        verify(initialImporter).importIfEligible(analysisId, result);
        verify(states, never()).fail(eq(work), anyString(), anyString(), anyString());
    }

    @Test
    void recordsOnlySafeProviderFailureDetails() {
        UUID analysisId = UUID.randomUUID();
        AnalysisWorkClaim work = work(analysisId);
        when(states.claim(analysisId)).thenReturn(Optional.of(work));
        when(storage.load("stored.pdf")).thenReturn(new ByteArrayResource("pdf".getBytes()));
        when(extraction.extract("application/pdf", "pdf".getBytes())).thenReturn("private CV text");
        when(interpreter.analyze("private CV text"))
                .thenThrow(new AiProviderException("PROVIDER_UNAVAILABLE", true));

        processor().process(analysisId);

        verify(states).fail(work, "private CV text", "PROVIDER_UNAVAILABLE",
                "The AI provider is temporarily unavailable. Try again later.");
        verify(states, never()).complete(eq(work), anyString(), anyString(), anyString(), anyString());
    }

    private CvAnalysisProcessor processor() {
        return new CvAnalysisProcessor(states, storage, extraction, interpreter, initialImporter);
    }

    private static AnalysisWorkClaim work(UUID analysisId) {
        return new AnalysisWorkClaim(analysisId, UUID.randomUUID(), "stored.pdf", "application/pdf");
    }
}
