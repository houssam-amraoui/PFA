package com.recruitai.job.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class JobLanguageId implements Serializable {
    private UUID jobId;
    private UUID languageId;

    protected JobLanguageId() {}

    public JobLanguageId(UUID jobId, UUID languageId) {
        this.jobId = jobId;
        this.languageId = languageId;
    }

    public UUID jobId() { return jobId; }
    public UUID languageId() { return languageId; }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof JobLanguageId value
                && Objects.equals(jobId, value.jobId) && Objects.equals(languageId, value.languageId);
    }

    @Override
    public int hashCode() { return Objects.hash(jobId, languageId); }
}
