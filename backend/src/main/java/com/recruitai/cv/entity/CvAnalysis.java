package com.recruitai.cv.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "cv_analyses")
public class CvAnalysis {
    @Id private UUID id;
    @Column(name = "cv_document_id", nullable = false) private UUID cvDocumentId;
    @Column(name = "candidate_profile_id", nullable = false) private UUID candidateProfileId;
    @Column(name = "attempt_number", nullable = false) private int attemptNumber;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private CvAnalysisStatus status;
    @Column(name = "extracted_text", columnDefinition = "text") private String extractedText;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "structured_result", columnDefinition = "jsonb") private String structuredResult;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "reviewed_result", columnDefinition = "jsonb") private String reviewedResult;
    @Column(name = "reviewed_at") private Instant reviewedAt;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "raw_ai_response", columnDefinition = "jsonb") private String rawAiResponse;
    @Column(length = 100) private String provider;
    @Column(length = 200) private String model;
    @Column(name = "error_code", length = 100) private String errorCode;
    @Column(name = "error_message", length = 1000) private String errorMessage;
    @Column(name = "captured_profile_version", nullable = false) private long capturedProfileVersion;
    @Column(name = "imported_profile_version") private Long importedProfileVersion;
    @Column(name = "worker_claim") private UUID workerClaim;
    @Column(name = "lease_expires_at") private Instant leaseExpiresAt;
    @Column(name = "retry_count", nullable = false) private int retryCount;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "started_at") private Instant startedAt;
    @Column(name = "completed_at") private Instant completedAt;

    protected CvAnalysis() {}

    public CvAnalysis(UUID cvDocumentId, UUID candidateProfileId, int attemptNumber,
            long capturedProfileVersion, Instant createdAt) {
        if (attemptNumber <= 0) throw new IllegalArgumentException("attemptNumber must be positive");
        if (capturedProfileVersion < 0) throw new IllegalArgumentException("capturedProfileVersion cannot be negative");
        this.id = UUID.randomUUID();
        this.cvDocumentId = Objects.requireNonNull(cvDocumentId);
        this.candidateProfileId = Objects.requireNonNull(candidateProfileId);
        this.attemptNumber = attemptNumber;
        this.status = CvAnalysisStatus.PENDING;
        this.capturedProfileVersion = capturedProfileVersion;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public UUID id() { return id; }
    public UUID cvDocumentId() { return cvDocumentId; }
    public UUID candidateProfileId() { return candidateProfileId; }
    public int attemptNumber() { return attemptNumber; }
    public CvAnalysisStatus status() { return status; }
    public String extractedText() { return extractedText; }
    public String structuredResult() { return structuredResult; }
    public String reviewedResult() { return reviewedResult; }
    public Instant reviewedAt() { return reviewedAt; }
    public String provider() { return provider; }
    public String model() { return model; }
    public String errorCode() { return errorCode; }
    public String errorMessage() { return errorMessage; }
    public long capturedProfileVersion() { return capturedProfileVersion; }
    public Long importedProfileVersion() { return importedProfileVersion; }
    public UUID workerClaim() { return workerClaim; }
    public Instant leaseExpiresAt() { return leaseExpiresAt; }
    public int retryCount() { return retryCount; }
    public Instant createdAt() { return createdAt; }
    public Instant startedAt() { return startedAt; }
    public Instant completedAt() { return completedAt; }

    public void start(UUID claim, Instant now, Instant leaseUntil) {
        if (status != CvAnalysisStatus.PENDING) throw new IllegalStateException("Analysis is not pending");
        workerClaim = Objects.requireNonNull(claim);
        startedAt = Objects.requireNonNull(now);
        leaseExpiresAt = Objects.requireNonNull(leaseUntil);
        status = CvAnalysisStatus.PROCESSING;
    }

    public boolean belongsToClaim(UUID claim) {
        return status == CvAnalysisStatus.PROCESSING && Objects.equals(workerClaim, claim);
    }

    public void complete(UUID claim, String text, String result, String providerName, String modelName, Instant now) {
        requireClaim(claim);
        extractedText = Objects.requireNonNull(text);
        structuredResult = Objects.requireNonNull(result);
        provider = requireText(providerName, "provider");
        model = requireText(modelName, "model");
        errorCode = null;
        errorMessage = null;
        workerClaim = null;
        leaseExpiresAt = null;
        completedAt = Objects.requireNonNull(now);
        status = CvAnalysisStatus.COMPLETED;
    }

    public void fail(UUID claim, String text, String code, String message, Instant now) {
        requireClaim(claim);
        extractedText = text;
        structuredResult = null;
        errorCode = requireText(code, "code");
        errorMessage = requireText(message, "message");
        workerClaim = null;
        leaseExpiresAt = null;
        completedAt = Objects.requireNonNull(now);
        status = CvAnalysisStatus.FAILED;
    }

    public boolean recoverExpired(Instant now, int maxRetries) {
        if (status != CvAnalysisStatus.PROCESSING || leaseExpiresAt == null || leaseExpiresAt.isAfter(now))
            return false;
        workerClaim = null;
        leaseExpiresAt = null;
        if (retryCount < maxRetries) {
            retryCount++;
            startedAt = null;
            status = CvAnalysisStatus.PENDING;
            return true;
        }
        structuredResult = null;
        errorCode = "PROCESSING_INTERRUPTED";
        errorMessage = "Analysis was interrupted repeatedly. Start a manual reanalysis to try again.";
        completedAt = Objects.requireNonNull(now);
        status = CvAnalysisStatus.FAILED;
        return false;
    }

    public void recordReview(String result, Instant now) {
        if (status != CvAnalysisStatus.COMPLETED)
            throw new IllegalStateException("Only completed analyses can be reviewed");
        reviewedResult = Objects.requireNonNull(result);
        reviewedAt = Objects.requireNonNull(now);
    }

    public void recordInitialImport(long profileVersion) {
        if (status != CvAnalysisStatus.COMPLETED)
            throw new IllegalStateException("Only completed analyses can initialize a profile");
        if (profileVersion < 0) throw new IllegalArgumentException("profileVersion cannot be negative");
        importedProfileVersion = profileVersion;
    }

    private void requireClaim(UUID claim) {
        if (!belongsToClaim(claim)) throw new IllegalStateException("Analysis worker claim is stale");
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " cannot be blank");
        return value;
    }
}
