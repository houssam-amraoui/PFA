package com.recruitai.candidate.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "certifications")
public class Certification {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "candidate_profile_id") private CandidateProfile profile;
    @Column(nullable = false, length = 200) private String name;
    @Column(length = 200) private String issuer;
    @Column(name = "issue_date") private LocalDate issueDate;
    @Column(name = "expiration_date") private LocalDate expirationDate;
    @Column(name = "credential_url", length = 2048) private String credentialUrl;
    @Column(nullable = false) private int position;
    protected Certification() {}
    public Certification(CandidateProfile profile, String name, String issuer, LocalDate issueDate,
            LocalDate expirationDate, String credentialUrl, int position) {
        this.id = UUID.randomUUID(); this.profile = profile; this.name = name; this.issuer = issuer;
        this.issueDate = issueDate; this.expirationDate = expirationDate; this.credentialUrl = credentialUrl; this.position = position;
    }
    public UUID id() { return id; } public String name() { return name; } public String issuer() { return issuer; }
    public LocalDate issueDate() { return issueDate; } public LocalDate expirationDate() { return expirationDate; }
    public String credentialUrl() { return credentialUrl; }
}
