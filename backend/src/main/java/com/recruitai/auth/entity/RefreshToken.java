package com.recruitai.auth.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="refresh_tokens")
public class RefreshToken {
    @Id private UUID id;
    @Column(name="session_id",nullable=false) private UUID sessionId;
    @Column(name="token_hash",nullable=false,columnDefinition="binary(32)") private byte[] tokenHash;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(name="expires_at",nullable=false) private Instant expiresAt;
    @Column(name="consumed_at") private Instant consumedAt;
    @Column(name="revoked_at") private Instant revokedAt;
    protected RefreshToken() {}
    public RefreshToken(UUID sessionId, byte[] hash, Instant createdAt, Instant expiresAt){
        id=UUID.randomUUID();this.sessionId=sessionId;this.tokenHash=hash;this.createdAt=createdAt;this.expiresAt=expiresAt;
    }
    public UUID sessionId(){return sessionId;}
    public boolean liveAt(Instant now){return consumedAt==null&&revokedAt==null&&expiresAt.isAfter(now);}
    public boolean consumed(){return consumedAt!=null;}
    public void consume(Instant now){consumedAt=now;}
    public void revoke(Instant now){if(revokedAt==null)revokedAt=now;}
}
