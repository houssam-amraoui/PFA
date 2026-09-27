package com.recruitai.matching.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess.EmbeddingSource;
import com.recruitai.matching.config.EmbeddingProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.stereotype.Component;

@Component
class CandidateEmbeddingInput {
    private final ObjectMapper mapper;
    private final EmbeddingProperties properties;

    CandidateEmbeddingInput(ObjectMapper mapper, EmbeddingProperties properties) {
        this.mapper = mapper;
        this.properties = properties;
    }

    Input render(EmbeddingSource source) {
        try {
            String value = "template=" + properties.getInputTemplateVersion() + "\n"
                    + mapper.writeValueAsString(source.professional());
            return new Input(value, MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (JsonProcessingException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Candidate embedding input could not be produced");
        }
    }

    record Input(String value, byte[] hash) {}
}
