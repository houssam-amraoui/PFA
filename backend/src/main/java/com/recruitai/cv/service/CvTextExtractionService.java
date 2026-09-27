package com.recruitai.cv.service;

import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CvTextExtractionService {
    private final List<CvTextExtractor> extractors;

    CvTextExtractionService(List<CvTextExtractor> extractors) {
        this.extractors = List.copyOf(extractors);
    }

    public String extract(String mimeType, byte[] content) {
        if (content == null || content.length == 0) {
            throw new CvTextExtractionException("NO_EXTRACTABLE_TEXT",
                    "No readable text could be extracted from this CV.");
        }
        return extractors.stream().filter(extractor -> extractor.supports(mimeType)).findFirst()
                .orElseThrow(() -> new CvTextExtractionException("TEXT_EXTRACTION_FAILED",
                        "The CV format is not supported for text extraction."))
                .extract(content);
    }
}
