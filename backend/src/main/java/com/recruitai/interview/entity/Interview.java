package com.recruitai.interview.entity;

import com.recruitai.interview.api.CandidateResponse;
import com.recruitai.interview.api.InterviewMode;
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
@Table(name = "interviews")
public class Interview {
    @Id private UUID id;
    @Column(name = "application_id", nullable = false) private UUID applicationId;
    @Column(name = "scheduled_by_user_id", nullable = false) private UUID scheduledByUserId;
    @Column(name = "scheduled_at", nullable = false) private Instant scheduledAt;
    @Column(name = "time_zone", nullable = false, length = 100) private String timeZone;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20) private InterviewMode mode;
    @Column(name = "location_or_url", nullable = false, length = 2048) private String locationOrUrl;
    @Column(columnDefinition = "text") private String instructions;
    @Enumerated(EnumType.STRING)
    @Column(name = "candidate_response", nullable = false, length = 20)
    private CandidateResponse candidateResponse;
    @Column(name = "responded_at") private Instant respondedAt;
    @Column(name = "response_request_version") private Long responseRequestVersion;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected Interview() {}

    public Interview(UUID applicationId, UUID scheduledByUserId, Instant scheduledAt,
            String timeZone, InterviewMode mode, String locationOrUrl, String instructions, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.applicationId = Objects.requireNonNull(applicationId);
        this.scheduledByUserId = Objects.requireNonNull(scheduledByUserId);
        this.scheduledAt = Objects.requireNonNull(scheduledAt);
        this.timeZone = Objects.requireNonNull(timeZone);
        this.mode = Objects.requireNonNull(mode);
        this.locationOrUrl = Objects.requireNonNull(locationOrUrl);
        this.instructions = instructions;
        this.candidateResponse = CandidateResponse.PENDING;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = createdAt;
    }

    public UUID id() { return id; }
    public UUID applicationId() { return applicationId; }
    public UUID scheduledByUserId() { return scheduledByUserId; }
    public Instant scheduledAt() { return scheduledAt; }
    public String timeZone() { return timeZone; }
    public InterviewMode mode() { return mode; }
    public String locationOrUrl() { return locationOrUrl; }
    public String instructions() { return instructions; }
    public CandidateResponse candidateResponse() { return candidateResponse; }
    public Instant respondedAt() { return respondedAt; }
    public Long responseRequestVersion() { return responseRequestVersion; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }

    public boolean update(Instant scheduledAt, String timeZone, InterviewMode mode,
            String locationOrUrl, String instructions, Instant updatedAt) {
        boolean material = !this.scheduledAt.equals(scheduledAt) || !this.timeZone.equals(timeZone)
                || this.mode != mode || !this.locationOrUrl.equals(locationOrUrl);
        this.scheduledAt = Objects.requireNonNull(scheduledAt);
        this.timeZone = Objects.requireNonNull(timeZone);
        this.mode = Objects.requireNonNull(mode);
        this.locationOrUrl = Objects.requireNonNull(locationOrUrl);
        this.instructions = instructions;
        this.updatedAt = Objects.requireNonNull(updatedAt);
        if (material) {
            this.candidateResponse = CandidateResponse.PENDING;
            this.respondedAt = null;
            this.responseRequestVersion = null;
        }
        return material;
    }

    public void respond(CandidateResponse response, long requestVersion, Instant respondedAt) {
        if (response == CandidateResponse.PENDING) throw new IllegalArgumentException("Pending is not a response");
        if (candidateResponse != CandidateResponse.PENDING)
            throw new IllegalStateException("A response was already recorded");
        this.candidateResponse = Objects.requireNonNull(response);
        this.respondedAt = Objects.requireNonNull(respondedAt);
        this.responseRequestVersion = requestVersion;
        this.updatedAt = respondedAt;
    }
}
