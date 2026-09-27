package com.recruitai.candidate.entity;

import com.recruitai.candidate.api.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Table(name = "candidate_skills")
public class CandidateSkill {
    @EmbeddedId private CandidateSkillId id;
    @MapsId("candidateProfileId") @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_profile_id") private CandidateProfile profile;
    @MapsId("skillId") @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_id") private Skill skill;
    @Enumerated(EnumType.STRING) @Column(name = "proficiency_level", length = 32) private ProficiencyLevel proficiencyLevel;
    @Column(name = "years_of_experience", precision = 4, scale = 2) private BigDecimal yearsOfExperience;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private CandidateSkillSource source;
    protected CandidateSkill() {}
    public CandidateSkill(CandidateProfile profile, Skill skill, ProficiencyLevel proficiencyLevel,
            BigDecimal yearsOfExperience, CandidateSkillSource source) {
        this.profile = profile; this.skill = skill; this.id = new CandidateSkillId(profile.id(), skill.id());
        this.proficiencyLevel = proficiencyLevel; this.yearsOfExperience = yearsOfExperience; this.source = source;
    }
    public Skill skill() { return skill; }
    public ProficiencyLevel proficiencyLevel() { return proficiencyLevel; }
    public BigDecimal yearsOfExperience() { return yearsOfExperience; }
    public CandidateSkillSource source() { return source; }
    @Override public boolean equals(Object value) { return value instanceof CandidateSkill other && Objects.equals(id, other.id); }
    @Override public int hashCode() { return Objects.hash(id); }
}
