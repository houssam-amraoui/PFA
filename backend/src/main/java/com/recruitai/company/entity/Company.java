package com.recruitai.company.entity;

import com.recruitai.company.api.VerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.sql.Types;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(name = "companies")
public class Company {
    @Id private UUID id;
    @Column(nullable = false, length = 200) private String name;
    @Column(columnDefinition = "text") private String description;
    @Column(length = 200) private String industry;
    @Column(length = 2048) private String website;
    @Column(length = 100) private String city;
    @JdbcTypeCode(Types.CHAR) @Column(columnDefinition = "char(2)") private String country;
    @Column(name = "logo_path", length = 1024) private String logoPath;
    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 20)
    private VerificationStatus verificationStatus;
    @Column(name = "verification_reason", length = 1000) private String verificationReason;
    @Column(name = "verification_decided_by") private UUID verificationDecidedBy;
    @Column(name = "verification_decided_at") private Instant verificationDecidedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    protected Company() {}

    public Company(String name, String description, String industry, String website,
            String city, String country, Instant now) {
        this.id = UUID.randomUUID();
        this.name = Objects.requireNonNull(name);
        this.description = description;
        this.industry = industry;
        this.website = website;
        this.city = city;
        this.country = country;
        this.verificationStatus = VerificationStatus.PENDING;
        this.createdAt = Objects.requireNonNull(now);
        this.updatedAt = now;
    }

    public UUID id() { return id; }
    public String name() { return name; }
    public String description() { return description; }
    public String industry() { return industry; }
    public String website() { return website; }
    public String city() { return city; }
    public String country() { return country; }
    public String logoPath() { return logoPath; }
    public VerificationStatus verificationStatus() { return verificationStatus; }
    public String verificationReason() { return verificationReason; }
    public Instant verificationDecidedAt() { return verificationDecidedAt; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }

    public void updateProfile(String name, String description, String industry, String website,
            String city, String country, Instant now) {
        this.name = Objects.requireNonNull(name);
        this.description = description;
        this.industry = industry;
        this.website = website;
        this.city = city;
        this.country = country;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public void decideVerification(VerificationStatus status, String reason, UUID actorId, Instant now) {
        if (status != VerificationStatus.VERIFIED && status != VerificationStatus.REJECTED) {
            throw new IllegalArgumentException("Unsupported verification decision");
        }
        this.verificationStatus = status;
        this.verificationReason = status == VerificationStatus.REJECTED ? Objects.requireNonNull(reason) : null;
        this.verificationDecidedBy = Objects.requireNonNull(actorId);
        this.verificationDecidedAt = Objects.requireNonNull(now);
        this.updatedAt = now;
    }
}
