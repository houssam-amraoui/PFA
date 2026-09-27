package com.recruitai.application.entity;

import com.recruitai.application.api.ApplicationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "application_status_history")
public class ApplicationStatusHistory {
    @Id private UUID id;
    @ManyToOne(optional = false)
    @JoinColumn(name = "application_id", nullable = false)
    private JobApplication application;
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 32)
    private ApplicationStatus fromStatus;
    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 32)
    private ApplicationStatus toStatus;
    @Column(name = "changed_by_user_id", nullable = false) private UUID changedByUserId;
    @Column(length = 1000) private String note;
    @Column(name = "changed_at", nullable = false) private Instant changedAt;

    protected ApplicationStatusHistory() {}

    public ApplicationStatusHistory(JobApplication application, ApplicationStatus fromStatus,
            ApplicationStatus toStatus, UUID changedByUserId, String note, Instant changedAt) {
        if ((fromStatus == null && toStatus != ApplicationStatus.SUBMITTED)
                || (fromStatus != null && fromStatus == toStatus))
            throw new IllegalArgumentException("Invalid application status history entry");
        this.id = UUID.randomUUID();
        this.application = Objects.requireNonNull(application);
        this.fromStatus = fromStatus;
        this.toStatus = Objects.requireNonNull(toStatus);
        this.changedByUserId = Objects.requireNonNull(changedByUserId);
        this.note = note;
        this.changedAt = Objects.requireNonNull(changedAt);
    }

    public UUID id() { return id; }
    public UUID applicationId() { return application.id(); }
    public ApplicationStatus fromStatus() { return fromStatus; }
    public ApplicationStatus toStatus() { return toStatus; }
    public UUID changedByUserId() { return changedByUserId; }
    public String note() { return note; }
    public Instant changedAt() { return changedAt; }
}
