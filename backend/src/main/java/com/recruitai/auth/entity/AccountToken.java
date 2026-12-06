package com.recruitai.auth.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="account_tokens")
public class AccountToken {
    @Id private UUID id;
    @Column(name="user_id",nullable=false) private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=32) private AccountTokenPurpose purpose;
    @Column(name="token_hash",nullable=false,columnDefinition="binary(32)") private byte[] tokenHash;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(name="expires_at",nullable=false) private Instant expiresAt;
    @Column(name="consumed_at") private Instant consumedAt;
    @Column(name="revoked_at") private Instant revokedAt;
    protected AccountToken() {}
    public AccountToken(UUID userId,AccountTokenPurpose purpose,byte[] hash,Instant createdAt,Instant expiresAt){
        id=UUID.randomUUID();this.userId=userId;this.purpose=purpose;tokenHash=hash;this.createdAt=createdAt;this.expiresAt=expiresAt;
    }
    public UUID userId(){return userId;}
    public boolean liveAt(Instant now){return consumedAt==null&&revokedAt==null&&expiresAt.isAfter(now);}
    public void consume(Instant now){consumedAt=now;}
    public void revoke(Instant now){if(revokedAt==null)revokedAt=now;}
}
