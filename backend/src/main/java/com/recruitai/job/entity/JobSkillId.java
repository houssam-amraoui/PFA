package com.recruitai.job.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class JobSkillId implements Serializable {
    private UUID jobId;
    private UUID skillId;

    protected JobSkillId() {}

    public JobSkillId(UUID jobId, UUID skillId) {
        this.jobId = jobId;
        this.skillId = skillId;
    }

    public UUID jobId() { return jobId; }
    public UUID skillId() { return skillId; }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof JobSkillId value
                && Objects.equals(jobId, value.jobId) && Objects.equals(skillId, value.skillId);
    }

    @Override
    public int hashCode() { return Objects.hash(jobId, skillId); }
}
