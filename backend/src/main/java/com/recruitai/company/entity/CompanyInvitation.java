package com.recruitai.company.entity;

import com.recruitai.company.api.InvitationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "company_invitations")
public class CompanyInvitation {
    @Id private UUID id;
    @Column(name = "company_id", nullable = false) private UUID companyId;
    @Column(nullable = false, length = 254) private String email;
    @Column(name = "token_hash", nullable = false, columnDefinition = "binary(32)") private byte[] tokenHash;
    @Column(name = "invited_by", nullable = false) private UUID invitedBy;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20) private InvitationStatus status;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "accepted_at") private Instant acceptedAt;
    @Column(name = "accepted_by") private UUID acceptedBy;
    @Column(name = "revoked_at") private Instant revokedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected CompanyInvitation() {}

    public CompanyInvitation(UUID companyId, String email, byte[] tokenHash, UUID invitedBy,
            Instant now, Instant expiresAt) {
        this.id = UUID.randomUUID();
        this.companyId = Objects.requireNonNull(companyId);
        this.email = Objects.requireNonNull(email);
        this.tokenHash = Objects.requireNonNull(tokenHash).clone();
        this.invitedBy = Objects.requireNonNull(invitedBy);
        this.status = InvitationStatus.PENDING;
        this.expiresAt = Objects.requireNonNull(expiresAt);
        this.createdAt = Objects.requireNonNull(now);
        this.updatedAt = now;
    }

    public UUID id() { return id; }
    public UUID companyId() { return companyId; }
    public String email() { return email; }
    public InvitationStatus status() { return status; }
    public Instant expiresAt() { return expiresAt; }
    public Instant createdAt() { return createdAt; }
    public boolean liveAt(Instant now) {
        return status == InvitationStatus.PENDING && expiresAt.isAfter(now);
    }
    public void expire(Instant now) {
        if (status == InvitationStatus.PENDING && !expiresAt.isAfter(now)) {
            status = InvitationStatus.EXPIRED;
            updatedAt = now;
        }
    }
    public void accept(UUID userId, Instant now) {
        if (!liveAt(now)) throw new IllegalStateException("Invitation is not live");
        status = InvitationStatus.ACCEPTED;
        acceptedAt = now;
        acceptedBy = Objects.requireNonNull(userId);
        updatedAt = now;
    }
}
