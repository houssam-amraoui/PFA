package com.recruitai.cv.service;

import com.recruitai.cv.config.CvProperties;
import org.springframework.stereotype.Component;

@Component
class ExtractedTextPolicy {
    private final int maxCharacters;

    ExtractedTextPolicy(CvProperties properties) {
        this.maxCharacters = properties.getMaxExtractedCharacters();
    }

    String validate(String text) {
        String normalized = text == null ? "" : text.replace('\u0000', ' ').strip();
        if (normalized.isBlank()) {
            throw new CvTextExtractionException("NO_EXTRACTABLE_TEXT",
                    "No readable text could be extracted from this CV.");
        }
        if (normalized.length() > maxCharacters) {
            throw new CvTextExtractionException("TEXT_EXTRACTION_FAILED",
                    "The CV contains too much text to analyze safely.");
        }
        return normalized;
    }
}
