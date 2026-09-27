package com.recruitai.application.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "recruiter_notes")
public class RecruiterNote {
    @Id private UUID id;
    @ManyToOne(optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private JobApplication application;
    @Column(name = "author_user_id", nullable = false) private UUID authorUserId;
    @Column(nullable = false, columnDefinition = "text") private String content;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected RecruiterNote() {}

    public RecruiterNote(JobApplication application, UUID authorUserId, String content, Instant now) {
        this.id = UUID.randomUUID();
        this.application = Objects.requireNonNull(application);
        this.authorUserId = Objects.requireNonNull(authorUserId);
        this.content = requiredContent(content);
        this.createdAt = Objects.requireNonNull(now);
        this.updatedAt = now;
    }

    public UUID id() { return id; }
    public UUID applicationId() { return application.id(); }
    public UUID authorUserId() { return authorUserId; }
    public String content() { return content; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }

    public void updateContent(String content, Instant changedAt) {
        this.content = requiredContent(content);
        this.updatedAt = Objects.requireNonNull(changedAt);
    }

    private static String requiredContent(String value) {
        String result = Objects.requireNonNull(value).trim();
        if (result.isEmpty() || result.length() > 5000) throw new IllegalArgumentException("Invalid recruiter note");
        return result;
    }
}
