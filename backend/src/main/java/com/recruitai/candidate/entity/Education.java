package com.recruitai.candidate.entity;

import com.recruitai.candidate.api.EducationLevel;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "education")
public class Education {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "candidate_profile_id") private CandidateProfile profile;
    @Column(nullable = false, length = 200) private String degree;
    @Column(name = "field_of_study", length = 200) private String fieldOfStudy;
    @Column(nullable = false, length = 200) private String institution;
    @Enumerated(EnumType.STRING) @Column(length = 32) private EducationLevel level;
    @Column(name = "start_date") private LocalDate startDate;
    @Column(name = "end_date") private LocalDate endDate;
    @Column(nullable = false) private int position;
    protected Education() {}
    public Education(CandidateProfile profile, String degree, String fieldOfStudy, String institution,
            EducationLevel level, LocalDate startDate, LocalDate endDate, int position) {
        this.id = UUID.randomUUID(); this.profile = profile; this.degree = degree; this.fieldOfStudy = fieldOfStudy;
        this.institution = institution; this.level = level; this.startDate = startDate; this.endDate = endDate; this.position = position;
    }
    public UUID id() { return id; } public String degree() { return degree; } public String fieldOfStudy() { return fieldOfStudy; }
    public String institution() { return institution; } public EducationLevel level() { return level; }
    public LocalDate startDate() { return startDate; } public LocalDate endDate() { return endDate; }
}
