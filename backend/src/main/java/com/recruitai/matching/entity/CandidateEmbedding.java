package com.recruitai.matching.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "candidate_embeddings")
public class CandidateEmbedding {
    @Id private UUID id;
    @Column(name = "candidate_profile_id", nullable = false, unique = true) private UUID candidateProfileId;
    @Column(name = "source_analysis_id", nullable = false) private UUID sourceAnalysisId;
    @Column(nullable = false, length = 100) private String provider;
    @Column(nullable = false, length = 200) private String model;
    @Column(name = "model_revision", nullable = false, length = 100) private String modelRevision;
    @Column(nullable = false) private int dimensions;
    @Column(name = "input_hash", nullable = false, columnDefinition = "bytea") private byte[] inputHash;
    @JdbcTypeCode(SqlTypes.VECTOR) @Column(columnDefinition = "vector") private float[] embedding;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private EmbeddingStatus status;
    @Column(name = "source_revision", nullable = false) private long sourceRevision;
    @Column(name = "worker_claim") private UUID workerClaim;
    @Column(name = "lease_expires_at") private Instant leaseExpiresAt;
    @Column(name = "retry_count", nullable = false) private int retryCount;
    @Column(name = "error_code", length = 100) private String errorCode;
    @Column(name = "generated_at") private Instant generatedAt;
    @Enumerated(EnumType.STRING) @Column(name = "matching_status", nullable = false, length = 20)
    private MatchingStatus matchingStatus;
    @Column(name = "matching_error_code", length = 100) private String matchingErrorCode;
    @Column(name = "matching_updated_at", nullable = false) private Instant matchingUpdatedAt;
    @Column(name = "last_scoring_version", length = 100) private String lastScoringVersion;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected CandidateEmbedding() {}

    public CandidateEmbedding(UUID profileId, UUID analysisId, long sourceRevision, String provider,
            String model, String modelRevision, int dimensions, byte[] inputHash, Instant now) {
        this.id = UUID.randomUUID(); this.candidateProfileId = Objects.requireNonNull(profileId);
        this.createdAt = Objects.requireNonNull(now);
        request(analysisId, sourceRevision, provider, model, modelRevision, dimensions, inputHash, now);
    }

    public void request(UUID analysisId, long revision, String provider, String model,
            String modelRevision, int dimensions, byte[] inputHash, Instant now) {
        this.sourceAnalysisId = Objects.requireNonNull(analysisId); this.sourceRevision = revision;
        this.provider = text(provider); this.model = text(model); this.modelRevision = text(modelRevision);
        if (dimensions <= 0) throw new IllegalArgumentException("dimensions must be positive");
        if (inputHash == null || inputHash.length != 32) throw new IllegalArgumentException("inputHash must be SHA-256");
        this.dimensions = dimensions; this.inputHash = Arrays.copyOf(inputHash, inputHash.length);
        this.embedding = null; this.status = EmbeddingStatus.PENDING; this.workerClaim = null;
        this.leaseExpiresAt = null; this.errorCode = null; this.generatedAt = null;
        this.matchingStatus = MatchingStatus.PENDING; this.matchingErrorCode = null;
        this.matchingUpdatedAt = now; this.lastScoringVersion = null; this.updatedAt = now;
    }

    public void start(UUID claim, Instant now, Instant leaseUntil) {
        if (status != EmbeddingStatus.PENDING) throw new IllegalStateException("Embedding is not pending");
        workerClaim = Objects.requireNonNull(claim); leaseExpiresAt = Objects.requireNonNull(leaseUntil);
        status = EmbeddingStatus.PROCESSING; updatedAt = Objects.requireNonNull(now);
    }
    public boolean belongsTo(UUID claim) { return status == EmbeddingStatus.PROCESSING && Objects.equals(workerClaim, claim); }
    public boolean targets(UUID analysisId, long revision, String provider, String model,
            String modelRevision, int dimensions, byte[] inputHash) {
        return Objects.equals(sourceAnalysisId, analysisId) && sourceRevision == revision
                && Objects.equals(this.provider, provider) && Objects.equals(this.model, model)
                && Objects.equals(this.modelRevision, modelRevision) && this.dimensions == dimensions
                && Arrays.equals(this.inputHash, inputHash);
    }
    public void complete(UUID claim, float[] vector, Instant now) {
        requireClaim(claim); embedding = Arrays.copyOf(vector, vector.length); status = EmbeddingStatus.READY;
        workerClaim = null; leaseExpiresAt = null; errorCode = null; generatedAt = now; updatedAt = now;
    }
    public void fail(UUID claim, String code, Instant now) {
        requireClaim(claim); embedding = null; status = EmbeddingStatus.FAILED; workerClaim = null;
        leaseExpiresAt = null; errorCode = text(code); generatedAt = null; updatedAt = now;
    }
    public void matchingStarted(Instant now) {
        matchingStatus = MatchingStatus.PROCESSING; matchingErrorCode = null; matchingUpdatedAt = now;
    }
    public void matchingCompleted(String scoringVersion, Instant now) {
        matchingStatus = MatchingStatus.READY; matchingErrorCode = null;
        lastScoringVersion = text(scoringVersion); matchingUpdatedAt = now;
    }
    public void matchingFailed(String code, Instant now) {
        matchingStatus = MatchingStatus.FAILED; matchingErrorCode = text(code); matchingUpdatedAt = now;
    }
    private void requireClaim(UUID claim) { if (!belongsTo(claim)) throw new IllegalStateException("Embedding claim is stale"); }
    private static String text(String value) { if (value == null || value.isBlank()) throw new IllegalArgumentException("value cannot be blank"); return value; }

    public UUID id() { return id; } public UUID candidateProfileId() { return candidateProfileId; }
    public UUID sourceAnalysisId() { return sourceAnalysisId; } public long sourceRevision() { return sourceRevision; }
    public String provider() { return provider; } public String model() { return model; }
    public String modelRevision() { return modelRevision; } public int dimensions() { return dimensions; }
    public byte[] inputHash() { return Arrays.copyOf(inputHash, inputHash.length); }
    public float[] embedding() { return embedding == null ? null : Arrays.copyOf(embedding, embedding.length); }
    public EmbeddingStatus status() { return status; } public UUID workerClaim() { return workerClaim; }
    public MatchingStatus matchingStatus() { return matchingStatus; }
    public String matchingErrorCode() { return matchingErrorCode; }
    public Instant matchingUpdatedAt() { return matchingUpdatedAt; }
    public String lastScoringVersion() { return lastScoringVersion; }
}
