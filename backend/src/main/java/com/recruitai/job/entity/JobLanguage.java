package com.recruitai.job.entity;

import com.recruitai.candidate.api.LanguageLevel;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "job_languages")
public class JobLanguage {
    @EmbeddedId private JobLanguageId id;
    @MapsId("jobId") @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "job_id", nullable = false) private Job job;
    @Enumerated(EnumType.STRING)
    @Column(name = "minimum_level", nullable = false, length = 32) private LanguageLevel minimumLevel;
    @Column(nullable = false) private boolean required;

    protected JobLanguage() {}

    public JobLanguage(Job job, UUID languageId, LanguageLevel minimumLevel, boolean required) {
        this.job = Objects.requireNonNull(job);
        this.id = new JobLanguageId(job.id(), Objects.requireNonNull(languageId));
        this.minimumLevel = Objects.requireNonNull(minimumLevel);
        this.required = required;
    }

    public UUID languageId() { return id.languageId(); }
    public LanguageLevel minimumLevel() { return minimumLevel; }
    public boolean required() { return required; }
}
