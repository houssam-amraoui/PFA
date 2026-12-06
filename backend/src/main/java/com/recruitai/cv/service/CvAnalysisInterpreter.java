package com.recruitai.cv.service;

import com.recruitai.ai.api.AiChatProvider;
import com.recruitai.ai.api.AiChatRequest;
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
        var request = CvAnalysisPrompt.request(extractedText);
        var response = provider.complete(request);
        try {
            return new AnalyzedCv(parser.parseProvider(response.content()), response.identity());
        } catch (InvalidAiOutputException exception) {
            // Retry once from the source facts; never feed untrusted output back as instructions.
            var retry = provider.complete(new AiChatRequest(request.systemPrompt()
                    + "\nThe previous response failed validation. Recheck all validation and date rules."
                    + " Return only the JSON object, without code fences or extra fields.",
                    request.userPrompt()));
            return new AnalyzedCv(parser.parseProvider(retry.content()), retry.identity());
        }
    }

    String json(CvAnalysisResult result) { return parser.json(result); }

    record AnalyzedCv(CvAnalysisResult result, AiProviderIdentity identity) {}
}
