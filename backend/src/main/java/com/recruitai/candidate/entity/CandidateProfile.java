package com.recruitai.candidate.entity;

import com.recruitai.candidate.api.*;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.sql.Types;
import java.time.Instant;
import java.util.*;
import org.hibernate.annotations.JdbcTypeCode;

@Entity
@Table(name = "candidate_profiles")
public class CandidateProfile {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false, unique = true) private UUID userId;
    @Column(length = 100) private String city;
    @JdbcTypeCode(Types.CHAR) @Column(columnDefinition = "char(2)") private String country;
    @Column(length = 30) private String phone;
    @Column(length = 200) private String headline;
    @Column(columnDefinition = "text") private String summary;
    @Column(name = "total_experience_years", precision = 4, scale = 2) private BigDecimal totalExperienceYears;
    @Enumerated(EnumType.STRING) @Column(name = "education_level", length = 32) private EducationLevel educationLevel;
    @Enumerated(EnumType.STRING) @Column(name = "profile_visibility", nullable = false, length = 20)
    private ProfileVisibility profileVisibility;
    @Column(name = "source_analysis_id") private UUID sourceAnalysisId;
    @Column(name = "profile_revision", nullable = false) private long profileRevision;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;

    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC, id ASC") private List<Experience> experiences = new ArrayList<>();
    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC, id ASC") private List<Education> education = new ArrayList<>();
    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC, id ASC") private List<Certification> certifications = new ArrayList<>();
    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<CandidateSkill> skills = new LinkedHashSet<>();
    @OneToMany(mappedBy = "profile", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<CandidateLanguage> languages = new LinkedHashSet<>();

    @ElementCollection
    @CollectionTable(name = "candidate_preferred_titles", joinColumns = @JoinColumn(name = "candidate_profile_id"))
    private Set<PreferredTitle> preferredJobTitles = new LinkedHashSet<>();
    @ElementCollection
    @CollectionTable(name = "candidate_preferred_locations", joinColumns = @JoinColumn(name = "candidate_profile_id"))
    private Set<PreferredLocation> preferredLocations = new LinkedHashSet<>();
    @ElementCollection(targetClass = WorkMode.class)
    @CollectionTable(name = "candidate_preferred_work_modes", joinColumns = @JoinColumn(name = "candidate_profile_id"))
    @Enumerated(EnumType.STRING) @Column(name = "work_mode", length = 20)
    private Set<WorkMode> preferredWorkModes = new LinkedHashSet<>();
    @ElementCollection(targetClass = ContractType.class)
    @CollectionTable(name = "candidate_preferred_contract_types", joinColumns = @JoinColumn(name = "candidate_profile_id"))
    @Enumerated(EnumType.STRING) @Column(name = "contract_type", length = 32)
    private Set<ContractType> preferredContractTypes = new LinkedHashSet<>();

    protected CandidateProfile() {}

    public CandidateProfile(UUID userId, Instant now) {
        this.id = UUID.randomUUID();
        this.userId = Objects.requireNonNull(userId);
        this.profileVisibility = ProfileVisibility.PRIVATE;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public UUID id() { return id; }
    public UUID userId() { return userId; }
    public String city() { return city; }
    public String country() { return country; }
    public String phone() { return phone; }
    public String headline() { return headline; }
    public String summary() { return summary; }
    public BigDecimal totalExperienceYears() { return totalExperienceYears; }
    public EducationLevel educationLevel() { return educationLevel; }
    public ProfileVisibility profileVisibility() { return profileVisibility; }
    public UUID sourceAnalysisId() { return sourceAnalysisId; }
    public long profileRevision() { return profileRevision; }
    public Instant updatedAt() { return updatedAt; }
    public long version() { return version; }
    public List<Experience> experiences() { return List.copyOf(experiences); }
    public List<Education> education() { return List.copyOf(education); }
    public List<Certification> certifications() { return List.copyOf(certifications); }
    public Set<CandidateSkill> skills() { return Set.copyOf(skills); }
    public Set<CandidateLanguage> languages() { return Set.copyOf(languages); }
    public Set<PreferredTitle> preferredJobTitles() { return Set.copyOf(preferredJobTitles); }
    public Set<PreferredLocation> preferredLocations() { return Set.copyOf(preferredLocations); }
    public Set<WorkMode> preferredWorkModes() { return Set.copyOf(preferredWorkModes); }
    public Set<ContractType> preferredContractTypes() { return Set.copyOf(preferredContractTypes); }

    public void updateScalars(String city, String country, String phone, String headline, String summary,
            BigDecimal totalExperienceYears, EducationLevel educationLevel, ProfileVisibility visibility, Instant now) {
        this.city = city; this.country = country; this.phone = phone; this.headline = headline; this.summary = summary;
        this.totalExperienceYears = totalExperienceYears; this.educationLevel = educationLevel;
        this.profileVisibility = Objects.requireNonNull(visibility); this.profileRevision++; this.updatedAt = now;
    }

    public void replaceSkills(Collection<CandidateSkill> values) { skills.clear(); skills.addAll(values); }
    public void replaceLanguages(Collection<CandidateLanguage> values) { languages.clear(); languages.addAll(values); }
    public void replaceExperiences(Collection<Experience> values) { experiences.clear(); experiences.addAll(values); }
    public void replaceEducation(Collection<Education> values) { education.clear(); education.addAll(values); }
    public void replaceCertifications(Collection<Certification> values) { certifications.clear(); certifications.addAll(values); }
    public void replacePreferences(Collection<PreferredTitle> titles, Collection<PreferredLocation> locations,
            Collection<WorkMode> modes, Collection<ContractType> contracts) {
        preferredJobTitles.clear(); preferredJobTitles.addAll(titles);
        preferredLocations.clear(); preferredLocations.addAll(locations);
        preferredWorkModes.clear(); preferredWorkModes.addAll(modes);
        preferredContractTypes.clear(); preferredContractTypes.addAll(contracts);
    }

    public void primaryCvChanged(Instant now) { this.updatedAt = Objects.requireNonNull(now); }

    public void adoptAnalysis(UUID analysisId, String headline, String summary,
            BigDecimal totalExperienceYears, EducationLevel educationLevel, Instant now) {
        this.sourceAnalysisId = Objects.requireNonNull(analysisId);
        this.headline = headline;
        this.summary = summary;
        this.totalExperienceYears = totalExperienceYears;
        this.educationLevel = educationLevel;
        this.profileRevision++;
        this.updatedAt = Objects.requireNonNull(now);
    }

    public boolean detachSourceAnalysis(UUID analysisId, Instant now) {
        if (!Objects.equals(sourceAnalysisId, analysisId)) return false;
        sourceAnalysisId = null;
        profileRevision++;
        updatedAt = Objects.requireNonNull(now);
        return true;
    }

    public boolean professionalContentEmpty() {
        return sourceAnalysisId == null && headline == null && summary == null && totalExperienceYears == null
                && educationLevel == null && skills.isEmpty() && languages.isEmpty() && experiences.isEmpty()
                && education.isEmpty() && certifications.isEmpty();
    }
}
