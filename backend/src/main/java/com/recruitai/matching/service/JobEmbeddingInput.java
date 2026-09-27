package com.recruitai.matching.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.job.api.JobEmbeddingAccess.EmbeddingSource;
import com.recruitai.matching.config.EmbeddingProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.springframework.stereotype.Component;

@Component
class JobEmbeddingInput {
    private final ObjectMapper mapper;
    private final EmbeddingProperties properties;

    JobEmbeddingInput(ObjectMapper mapper, EmbeddingProperties properties) {
        this.mapper = mapper;
        this.properties = properties;
    }

    Input render(EmbeddingSource source) {
        try {
            String value = "template=" + properties.getJobInputTemplateVersion() + "\n"
                    + mapper.writeValueAsString(source);
            return new Input(value, MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (JsonProcessingException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Job embedding input could not be produced");
        }
    }

    record Input(String value, byte[] hash) {}
}
