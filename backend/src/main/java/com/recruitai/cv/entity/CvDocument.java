package com.recruitai.cv.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "cv_documents")
public class CvDocument {
    @Id private UUID id;
    @Column(name = "candidate_profile_id", nullable = false) private UUID candidateProfileId;
    @Column(name = "original_filename", nullable = false, length = 255) private String originalFilename;
    @Column(name = "stored_filename", nullable = false, unique = true, length = 255) private String storedFilename;
    @Column(name = "storage_key", nullable = false, unique = true, length = 1024) private String storageKey;
    @Column(name = "mime_type", nullable = false, length = 100) private String mimeType;
    @Column(name = "size_bytes", nullable = false) private long sizeBytes;
    @Column(name = "primary_cv", nullable = false) private boolean primary;
    @Column(name = "uploaded_at", nullable = false) private Instant uploadedAt;
    @Column(name = "deletion_pending_at") private Instant deletionPendingAt;
    @Version @Column(nullable = false) private long version;

    protected CvDocument() {}

    public CvDocument(UUID candidateProfileId, String originalFilename, String storedFilename,
            String storageKey, String mimeType, long sizeBytes, Instant uploadedAt) {
        this.id = UUID.randomUUID();
        this.candidateProfileId = Objects.requireNonNull(candidateProfileId);
        this.originalFilename = Objects.requireNonNull(originalFilename);
        this.storedFilename = Objects.requireNonNull(storedFilename);
        this.storageKey = Objects.requireNonNull(storageKey);
        this.mimeType = Objects.requireNonNull(mimeType);
        this.sizeBytes = sizeBytes;
        this.uploadedAt = Objects.requireNonNull(uploadedAt);
    }

    public UUID id() { return id; }
    public UUID candidateProfileId() { return candidateProfileId; }
    public String originalFilename() { return originalFilename; }
    public String storedFilename() { return storedFilename; }
    public String storageKey() { return storageKey; }
    public String mimeType() { return mimeType; }
    public long sizeBytes() { return sizeBytes; }
    public boolean primary() { return primary; }
    public Instant uploadedAt() { return uploadedAt; }
    public Instant deletionPendingAt() { return deletionPendingAt; }
    public long version() { return version; }

    public void selectPrimary() {
        if (deletionPendingAt != null) throw new IllegalStateException("Deleting CV cannot be primary");
        primary = true;
    }
    public void clearPrimary() { primary = false; }
    public void markDeletionPending(Instant now) { primary = false; deletionPendingAt = Objects.requireNonNull(now); }
}
