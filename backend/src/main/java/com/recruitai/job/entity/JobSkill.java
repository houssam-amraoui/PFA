package com.recruitai.job.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "job_skills")
public class JobSkill {
    @EmbeddedId private JobSkillId id;
    @MapsId("jobId") @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false) private Job job;
    @Column(nullable = false) private boolean required;
    @Column(nullable = false, precision = 5, scale = 2) private BigDecimal weight;

    protected JobSkill() {}

    public JobSkill(Job job, UUID skillId, boolean required, BigDecimal weight) {
        this.job = Objects.requireNonNull(job);
        this.id = new JobSkillId(job.id(), Objects.requireNonNull(skillId));
        this.required = required;
        this.weight = Objects.requireNonNull(weight);
    }

    public UUID skillId() { return id.skillId(); }
    public boolean required() { return required; }
    public BigDecimal weight() { return weight; }
}
