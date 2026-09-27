package com.recruitai.candidate.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "experiences")
public class Experience {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "candidate_profile_id") private CandidateProfile profile;
    @Column(name = "job_title", nullable = false, length = 200) private String jobTitle;
    @Column(name = "company_name", nullable = false, length = 200) private String companyName;
    @Column(name = "start_date", nullable = false) private LocalDate startDate;
    @Column(name = "end_date") private LocalDate endDate;
    @Column(nullable = false) private boolean current;
    @Column(columnDefinition = "text") private String description;
    @Column(nullable = false) private int position;
    protected Experience() {}
    public Experience(CandidateProfile profile, String jobTitle, String companyName, LocalDate startDate,
            LocalDate endDate, boolean current, String description, int position) {
        this.id = UUID.randomUUID(); this.profile = profile; this.jobTitle = jobTitle; this.companyName = companyName;
        this.startDate = startDate; this.endDate = endDate; this.current = current; this.description = description; this.position = position;
    }
    public UUID id() { return id; } public String jobTitle() { return jobTitle; } public String companyName() { return companyName; }
    public LocalDate startDate() { return startDate; } public LocalDate endDate() { return endDate; }
    public boolean current() { return current; } public String description() { return description; }
}
