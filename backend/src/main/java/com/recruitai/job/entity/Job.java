package com.recruitai.job.entity;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.job.api.JobStatus;
import com.recruitai.job.api.JobModerationAction;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(name = "jobs")
public class Job {
    @Id private UUID id;
    @Column(name = "company_id", nullable = false) private UUID companyId;
    @Column(name = "created_by_user_id", nullable = false) private UUID createdByUserId;
    @Column(nullable = false, length = 200) private String title;
    @Column(columnDefinition = "text") private String description;
    @Column(length = 100) private String city;
    @JdbcTypeCode(Types.CHAR) @Column(columnDefinition = "char(2)") private String country;
    @Enumerated(EnumType.STRING) @Column(name = "work_mode", length = 20) private WorkMode workMode;
    @Enumerated(EnumType.STRING) @Column(name = "contract_type", length = 32) private ContractType contractType;
    @Column(name = "minimum_experience_years", precision = 4, scale = 2) private BigDecimal minimumExperienceYears;
    @Enumerated(EnumType.STRING) @Column(name = "education_level", length = 32) private EducationLevel educationLevel;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private JobStatus status;
    @Column(name = "application_deadline") private Instant applicationDeadline;
    @Column(name = "published_at") private Instant publishedAt;
    @Column(name = "content_revision", nullable = false) private long contentRevision;
    @Enumerated(EnumType.STRING)
    @Column(name = "moderation_action", length = 20) private JobModerationAction moderationAction;
    @Column(name = "moderation_reason", length = 1000) private String moderationReason;
    @Column(name = "moderated_by") private UUID moderatedBy;
    @Column(name = "moderated_at") private Instant moderatedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;
    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id.skillId ASC") private List<JobSkill> skills = new ArrayList<>();
    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id.languageId ASC") private List<JobLanguage> languages = new ArrayList<>();

    protected Job() {}

    public Job(UUID companyId, UUID createdByUserId, String title, Instant now) {
        this.id = UUID.randomUUID();
        this.companyId = Objects.requireNonNull(companyId);
        this.createdByUserId = Objects.requireNonNull(createdByUserId);
        this.title = Objects.requireNonNull(title);
        this.status = JobStatus.DRAFT;
        this.createdAt = Objects.requireNonNull(now);
        this.updatedAt = now;
    }

    public void updateContent(String title, String description, String city, String country,
            WorkMode workMode, ContractType contractType, BigDecimal minimumExperienceYears,
            EducationLevel educationLevel, Instant applicationDeadline, Instant now) {
        this.title = Objects.requireNonNull(title);
        this.description = description;
        this.city = city;
        this.country = country;
        this.workMode = workMode;
        this.contractType = contractType;
        this.minimumExperienceYears = minimumExperienceYears;
        this.educationLevel = educationLevel;
        this.applicationDeadline = applicationDeadline;
        this.contentRevision++;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void replaceSkills(List<JobSkill> replacements) {
        skills.clear();
        skills.addAll(replacements);
    }

    public void replaceLanguages(List<JobLanguage> replacements) {
        languages.clear();
        languages.addAll(replacements);
    }

    public void publish(Instant now) {
        status = JobStatus.PUBLISHED;
        publishedAt = Objects.requireNonNull(now);
        updatedAt = now;
    }

    public void close(Instant now) {
        status = JobStatus.CLOSED;
        updatedAt = Objects.requireNonNull(now);
    }

    public void archive(Instant now) {
        status = JobStatus.ARCHIVED;
        updatedAt = Objects.requireNonNull(now);
    }

    public void moderate(JobModerationAction action, String reason, UUID actorId, Instant now) {
        if (action == JobModerationAction.CLOSE) close(now);
        else if (action == JobModerationAction.ARCHIVE) archive(now);
        else throw new IllegalArgumentException("Unsupported moderation action");
        moderationAction = Objects.requireNonNull(action);
        moderationReason = Objects.requireNonNull(reason);
        moderatedBy = Objects.requireNonNull(actorId);
        moderatedAt = Objects.requireNonNull(now);
    }

    public UUID id() { return id; }
    public UUID companyId() { return companyId; }
    public UUID createdByUserId() { return createdByUserId; }
    public String title() { return title; }
    public String description() { return description; }
    public String city() { return city; }
    public String country() { return country; }
    public WorkMode workMode() { return workMode; }
    public ContractType contractType() { return contractType; }
    public BigDecimal minimumExperienceYears() { return minimumExperienceYears; }
    public EducationLevel educationLevel() { return educationLevel; }
    public JobStatus status() { return status; }
    public Instant applicationDeadline() { return applicationDeadline; }
    public Instant publishedAt() { return publishedAt; }
    public long contentRevision() { return contentRevision; }
    public JobModerationAction moderationAction() { return moderationAction; }
    public String moderationReason() { return moderationReason; }
    public Instant moderatedAt() { return moderatedAt; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }
    public List<JobSkill> skills() { return List.copyOf(skills); }
    public List<JobLanguage> languages() { return List.copyOf(languages); }
}
