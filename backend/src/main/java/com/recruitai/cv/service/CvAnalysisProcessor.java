package com.recruitai.cv.service;

import com.recruitai.ai.api.AiProviderException;
import com.recruitai.cv.service.CvAnalysisStateService.AnalysisWorkClaim;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
class CvAnalysisProcessor {
    private final CvAnalysisStateService states;
    private final CvFileStorage storage;
    private final CvTextExtractionService extraction;
    private final CvAnalysisInterpreter interpreter;
    private final CvInitialAnalysisImporter initialImporter;

    CvAnalysisProcessor(CvAnalysisStateService states, CvFileStorage storage,
            CvTextExtractionService extraction, CvAnalysisInterpreter interpreter,
            CvInitialAnalysisImporter initialImporter) {
        this.states = states;
        this.storage = storage;
        this.extraction = extraction;
        this.interpreter = interpreter;
        this.initialImporter = initialImporter;
    }

    void process(UUID analysisId) {
        var claimed = states.claim(analysisId);
        if (claimed.isEmpty()) return;
        AnalysisWorkClaim work = claimed.get();
        String extractedText = null;
        try {
            byte[] content;
            try (InputStream input = storage.load(work.storageKey()).getInputStream()) {
                content = input.readAllBytes();
            }
            extractedText = extraction.extract(work.mimeType(), content);
            var analyzed = interpreter.analyze(extractedText);
            if (states.complete(work, extractedText, interpreter.json(analyzed.result()),
                    analyzed.identity().provider(), analyzed.identity().model())) {
                initialImporter.importIfEligible(work.analysisId(), analyzed.result());
            }
        } catch (CvTextExtractionException exception) {
            states.fail(work, null, exception.code(), message(exception.code()));
        } catch (InvalidAiOutputException exception) {
            states.fail(work, extractedText, "INVALID_AI_OUTPUT", message("INVALID_AI_OUTPUT"));
        } catch (AiProviderException exception) {
            states.fail(work, extractedText, exception.code(), message(exception.code()));
        } catch (IOException | RuntimeException exception) {
            states.fail(work, extractedText, "PROCESSING_FAILED", message("PROCESSING_FAILED"));
        }
    }

    private static String message(String code) {
        return switch (code) {
            case "NO_EXTRACTABLE_TEXT" -> "No readable text could be extracted from this CV.";
            case "TEXT_EXTRACTION_FAILED" -> "The CV text could not be extracted.";
            case "PROVIDER_TIMEOUT" -> "The AI provider timed out. Try again later.";
            case "PROVIDER_UNAVAILABLE" -> "The AI provider is temporarily unavailable. Try again later.";
            case "INVALID_AI_OUTPUT" -> "The AI provider returned data that could not be validated.";
            default -> "The CV could not be analyzed. Try again later.";
        };
    }
}
