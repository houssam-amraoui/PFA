package com.recruitai.auth.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="auth_sessions")
public class AuthSession {
    @Id private UUID id;
    @Column(name="user_id",nullable=false) private UUID userId;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(name="expires_at",nullable=false) private Instant expiresAt;
    @Column(name="revoked_at") private Instant revokedAt;
    @Column(name="revocation_reason",length=100) private String revocationReason;
    protected AuthSession() {}
    public AuthSession(UUID userId, Instant createdAt, Instant expiresAt) {
        this.id=UUID.randomUUID(); this.userId=userId; this.createdAt=createdAt; this.expiresAt=expiresAt;
    }
    public UUID id(){return id;} public UUID userId(){return userId;} public Instant expiresAt(){return expiresAt;}
    public boolean activeAt(Instant now){return revokedAt==null && expiresAt.isAfter(now);}
    public void revoke(Instant now,String reason){if(revokedAt==null){revokedAt=now;revocationReason=reason;}}
}
