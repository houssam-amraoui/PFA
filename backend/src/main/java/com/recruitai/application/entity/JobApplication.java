package com.recruitai.application.entity;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.application.service.ApplicationTransitions;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "job_applications")
public class JobApplication {
    @Id private UUID id;
    @Column(name = "candidate_profile_id", nullable = false) private UUID candidateProfileId;
    @Column(name = "job_id", nullable = false) private UUID jobId;
    @Column(name = "cv_document_id", nullable = false) private UUID cvDocumentId;
    @Enumerated(EnumType.STRING)
    @Column(name = "current_status", nullable = false, length = 32)
    private ApplicationStatus currentStatus;
    @Column(name = "cover_letter", columnDefinition = "text") private String coverLetter;
    @Column(name = "submitted_at", nullable = false) private Instant submittedAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected JobApplication() {}

    public JobApplication(UUID candidateProfileId, UUID jobId, UUID cvDocumentId,
            String coverLetter, Instant submittedAt) {
        this.id = UUID.randomUUID();
        this.candidateProfileId = Objects.requireNonNull(candidateProfileId);
        this.jobId = Objects.requireNonNull(jobId);
        this.cvDocumentId = Objects.requireNonNull(cvDocumentId);
        this.currentStatus = ApplicationStatus.SUBMITTED;
        this.coverLetter = coverLetter;
        this.submittedAt = Objects.requireNonNull(submittedAt);
        this.updatedAt = submittedAt;
    }

    public UUID id() { return id; }
    public UUID candidateProfileId() { return candidateProfileId; }
    public UUID jobId() { return jobId; }
    public UUID cvDocumentId() { return cvDocumentId; }
    public ApplicationStatus currentStatus() { return currentStatus; }
    public String coverLetter() { return coverLetter; }
    public Instant submittedAt() { return submittedAt; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }

    public void transitionByRecruiter(ApplicationStatus nextStatus, Instant changedAt) {
        ApplicationTransitions.requireRecruiterTransition(currentStatus, nextStatus);
        changeStatus(nextStatus, changedAt);
    }

    public void withdraw(Instant changedAt) {
        ApplicationTransitions.requireWithdrawal(currentStatus);
        changeStatus(ApplicationStatus.WITHDRAWN, changedAt);
    }

    public void markInterviewScheduled(Instant changedAt) {
        ApplicationTransitions.requireInterviewScheduling(currentStatus);
        if (currentStatus == ApplicationStatus.SHORTLISTED) changeStatus(ApplicationStatus.INTERVIEW, changedAt);
    }

    private void changeStatus(ApplicationStatus nextStatus, Instant changedAt) {
        this.currentStatus = Objects.requireNonNull(nextStatus);
        this.updatedAt = Objects.requireNonNull(changedAt);
    }
}
