package com.recruitai.company.entity;

import com.recruitai.company.api.MembershipRole;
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
@Table(name = "company_memberships")
public class CompanyMembership {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false, unique = true) private UUID userId;
    @Column(name = "company_id", nullable = false) private UUID companyId;
    @Enumerated(EnumType.STRING)
    @Column(name = "membership_role", nullable = false, length = 32)
    private MembershipRole membershipRole;
    @Column(nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected CompanyMembership() {}

    public CompanyMembership(UUID userId, UUID companyId, MembershipRole membershipRole, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId);
        this.companyId = Objects.requireNonNull(companyId);
        this.membershipRole = Objects.requireNonNull(membershipRole);
        this.active = true;
        this.createdAt = Objects.requireNonNull(now);
        this.updatedAt = now;
    }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public UUID companyId() { return companyId; }
    public MembershipRole membershipRole() { return membershipRole; }
    public boolean active() { return active; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }

    public void changeActive(boolean active, Instant now) {
        this.active = active;
        this.updatedAt = Objects.requireNonNull(now);
    }
}
