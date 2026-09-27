package com.recruitai.cv.service;

import com.recruitai.ai.api.AiChatProvider;
import com.recruitai.ai.api.AiProviderIdentity;
import com.recruitai.cv.dto.CvAnalysisResult;
import org.springframework.stereotype.Service;

@Service
final class CvAnalysisInterpreter {
    private final AiChatProvider provider;
    private final CvAnalysisResultParser parser;

    CvAnalysisInterpreter(AiChatProvider provider, CvAnalysisResultParser parser) {
        this.provider = provider;
        this.parser = parser;
    }

    AnalyzedCv analyze(String extractedText) {
        var response = provider.complete(CvAnalysisPrompt.request(extractedText));
        return new AnalyzedCv(parser.parse(response.content()), response.identity());
    }

    String json(CvAnalysisResult result) { return parser.json(result); }

    record AnalyzedCv(CvAnalysisResult result, AiProviderIdentity identity) {}
}
