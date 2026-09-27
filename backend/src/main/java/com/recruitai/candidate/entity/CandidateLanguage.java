package com.recruitai.candidate.entity;

import com.recruitai.candidate.api.LanguageLevel;
import jakarta.persistence.*;
import java.util.Objects;

@Entity
@Table(name = "candidate_languages")
public class CandidateLanguage {
    @EmbeddedId private CandidateLanguageId id;
    @MapsId("candidateProfileId") @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidate_profile_id") private CandidateProfile profile;
    @MapsId("languageId") @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "language_id") private Language language;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private LanguageLevel level;
    protected CandidateLanguage() {}
    public CandidateLanguage(CandidateProfile profile, Language language, LanguageLevel level) {
        this.profile = profile; this.language = language;
        this.id = new CandidateLanguageId(profile.id(), language.id()); this.level = level;
    }
    public Language language() { return language; }
    public LanguageLevel level() { return level; }
    @Override public boolean equals(Object value) { return value instanceof CandidateLanguage other && Objects.equals(id, other.id); }
    @Override public int hashCode() { return Objects.hash(id); }
}
