package com.recruitai.matching.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "match_results", uniqueConstraints = @UniqueConstraint(
        name = "uq_match_results_candidate_job", columnNames = {"candidate_profile_id", "job_id"}))
public class MatchResult {
    @Id private UUID id;
    @Column(name = "candidate_profile_id", nullable = false) private UUID candidateProfileId;
    @Column(name = "job_id", nullable = false) private UUID jobId;
    @Column(name = "source_analysis_id", nullable = false) private UUID sourceAnalysisId;
    @Column(name = "profile_revision", nullable = false) private long profileRevision;
    @Column(name = "job_revision", nullable = false) private long jobRevision;
    @Column(nullable = false, length = 100) private String provider;
    @Column(nullable = false, length = 200) private String model;
    @Column(name = "model_revision", nullable = false, length = 100) private String modelRevision;
    @Column(nullable = false) private int dimensions;
    @Column(name = "scoring_version", nullable = false, length = 100) private String scoringVersion;
    @Column(name = "total_score", nullable = false, precision = 5, scale = 2) private BigDecimal totalScore;
    @Column(name = "skill_score", precision = 5, scale = 2) private BigDecimal skillScore;
    @Column(name = "skill_applicable", nullable = false) private boolean skillApplicable;
    @Column(name = "skill_weight", nullable = false, precision = 12, scale = 10) private BigDecimal skillWeight;
    @Column(name = "experience_score", precision = 5, scale = 2) private BigDecimal experienceScore;
    @Column(name = "experience_applicable", nullable = false) private boolean experienceApplicable;
    @Column(name = "experience_weight", nullable = false, precision = 12, scale = 10) private BigDecimal experienceWeight;
    @Column(name = "education_score", precision = 5, scale = 2) private BigDecimal educationScore;
    @Column(name = "education_applicable", nullable = false) private boolean educationApplicable;
    @Column(name = "education_weight", nullable = false, precision = 12, scale = 10) private BigDecimal educationWeight;
    @Column(name = "location_score", precision = 5, scale = 2) private BigDecimal locationScore;
    @Column(name = "location_applicable", nullable = false) private boolean locationApplicable;
    @Column(name = "location_weight", nullable = false, precision = 12, scale = 10) private BigDecimal locationWeight;
    @Column(name = "language_score", precision = 5, scale = 2) private BigDecimal languageScore;
    @Column(name = "language_applicable", nullable = false) private boolean languageApplicable;
    @Column(name = "language_weight", nullable = false, precision = 12, scale = 10) private BigDecimal languageWeight;
    @Column(name = "semantic_score", nullable = false, precision = 5, scale = 2) private BigDecimal semanticScore;
    @Column(name = "semantic_applicable", nullable = false) private boolean semanticApplicable;
    @Column(name = "semantic_weight", nullable = false, precision = 12, scale = 10) private BigDecimal semanticWeight;
    @JdbcTypeCode(SqlTypes.JSON) @Column(name = "component_evidence", nullable = false, columnDefinition = "jsonb")
    private String componentEvidence;
    @Column(nullable = false, columnDefinition = "text") private String explanation;
    @Column(name = "calculated_at", nullable = false) private Instant calculatedAt;
    @OneToMany(mappedBy = "matchResult", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("skillName ASC, id ASC") private List<MatchSkillDetail> skillDetails = new ArrayList<>();

    protected MatchResult() {}

    public MatchResult(UUID candidateProfileId, UUID jobId, UUID sourceAnalysisId,
            long profileRevision, long jobRevision, String provider, String model,
            String modelRevision, int dimensions, String scoringVersion, BigDecimal totalScore,
            StoredComponent skills, StoredComponent experience, StoredComponent education,
            StoredComponent location, StoredComponent language, StoredComponent semantic,
            String componentEvidence, String explanation, Instant calculatedAt) {
        if (profileRevision < 0 || jobRevision < 0) throw new IllegalArgumentException("revisions cannot be negative");
        if (dimensions <= 0) throw new IllegalArgumentException("dimensions must be positive");
        this.id = UUID.randomUUID();
        this.candidateProfileId = Objects.requireNonNull(candidateProfileId);
        this.jobId = Objects.requireNonNull(jobId);
        this.sourceAnalysisId = Objects.requireNonNull(sourceAnalysisId);
        this.profileRevision = profileRevision;
        this.jobRevision = jobRevision;
        this.provider = requireText(provider, "provider");
        this.model = requireText(model, "model");
        this.modelRevision = requireText(modelRevision, "modelRevision");
        this.dimensions = dimensions;
        this.scoringVersion = requireText(scoringVersion, "scoringVersion");
        this.totalScore = score(totalScore, "totalScore");
        assignComponents(skills, experience, education, location, language, semantic);
        this.componentEvidence = requireText(componentEvidence, "componentEvidence");
        this.explanation = requireText(explanation, "explanation");
        this.calculatedAt = Objects.requireNonNull(calculatedAt);
    }

    public void replace(UUID sourceAnalysisId, long profileRevision, long jobRevision,
            String provider, String model, String modelRevision, int dimensions, String scoringVersion,
            BigDecimal totalScore, StoredComponent skills, StoredComponent experience,
            StoredComponent education, StoredComponent location, StoredComponent language,
            StoredComponent semantic, String componentEvidence, Instant calculatedAt) {
        if (profileRevision < 0 || jobRevision < 0) throw new IllegalArgumentException("revisions cannot be negative");
        if (dimensions <= 0) throw new IllegalArgumentException("dimensions must be positive");
        this.sourceAnalysisId = Objects.requireNonNull(sourceAnalysisId);
        this.profileRevision = profileRevision; this.jobRevision = jobRevision;
        this.provider = requireText(provider, "provider"); this.model = requireText(model, "model");
        this.modelRevision = requireText(modelRevision, "modelRevision"); this.dimensions = dimensions;
        this.scoringVersion = requireText(scoringVersion, "scoringVersion");
        this.totalScore = score(totalScore, "totalScore");
        assignComponents(skills, experience, education, location, language, semantic);
        this.componentEvidence = requireText(componentEvidence, "componentEvidence");
        this.calculatedAt = Objects.requireNonNull(calculatedAt);
    }

    public void replaceSkillDetails(List<SkillDetailData> details) {
        Objects.requireNonNull(details, "details");
        Map<UUID, SkillDetailData> replacements = details.stream().collect(Collectors.toMap(
                SkillDetailData::skillId, Function.identity(), (left, right) -> {
                    throw new IllegalArgumentException("duplicate match skill detail");
                }));
        skillDetails.removeIf(detail -> !replacements.containsKey(detail.skillId()));
        Map<UUID, MatchSkillDetail> existing = skillDetails.stream()
                .collect(Collectors.toMap(MatchSkillDetail::skillId, Function.identity()));
        for (SkillDetailData detail : details) {
            MatchSkillDetail current = existing.get(detail.skillId());
            if (current == null) addSkillDetail(detail.skillId(), detail.skillName(), detail.matchType());
            else current.update(detail.skillName(), detail.matchType());
        }
    }

    public void setExplanation(String explanation) {
        this.explanation = requireText(explanation, "explanation");
    }

    private void assignComponents(StoredComponent skills, StoredComponent experience,
            StoredComponent education, StoredComponent location, StoredComponent language,
            StoredComponent semantic) {
        skills.validate(false); experience.validate(false); education.validate(false);
        location.validate(false); language.validate(false); semantic.validate(true);
        skillScore = skills.score(); skillApplicable = skills.applicable(); skillWeight = skills.effectiveWeight();
        experienceScore = experience.score(); experienceApplicable = experience.applicable(); experienceWeight = experience.effectiveWeight();
        educationScore = education.score(); educationApplicable = education.applicable(); educationWeight = education.effectiveWeight();
        locationScore = location.score(); locationApplicable = location.applicable(); locationWeight = location.effectiveWeight();
        languageScore = language.score(); languageApplicable = language.applicable(); languageWeight = language.effectiveWeight();
        semanticScore = semantic.score(); semanticApplicable = semantic.applicable(); semanticWeight = semantic.effectiveWeight();
        BigDecimal sum = skillWeight.add(experienceWeight).add(educationWeight).add(locationWeight)
                .add(languageWeight).add(semanticWeight);
        if (sum.subtract(BigDecimal.ONE).abs().compareTo(new BigDecimal("0.000001")) > 0)
            throw new IllegalArgumentException("effective weights must sum to one");
    }

    public void addSkillDetail(UUID skillId, String skillName, MatchSkillType matchType) {
        if (skillDetails.stream().anyMatch(detail -> detail.skillId().equals(skillId)))
            throw new IllegalArgumentException("duplicate match skill detail");
        skillDetails.add(new MatchSkillDetail(this, skillId, skillName, matchType));
    }

    private static BigDecimal score(BigDecimal value, String name) {
        Objects.requireNonNull(value, name);
        if (value.signum() < 0 || value.compareTo(BigDecimal.valueOf(100)) > 0)
            throw new IllegalArgumentException(name + " must be between 0 and 100");
        return value;
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " cannot be blank");
        return value;
    }

    public UUID id() { return id; }
    public UUID candidateProfileId() { return candidateProfileId; }
    public UUID jobId() { return jobId; }
    public UUID sourceAnalysisId() { return sourceAnalysisId; }
    public BigDecimal totalScore() { return totalScore; }
    public long profileRevision() { return profileRevision; }
    public long jobRevision() { return jobRevision; }
    public String provider() { return provider; }
    public String model() { return model; }
    public String modelRevision() { return modelRevision; }
    public int dimensions() { return dimensions; }
    public String scoringVersion() { return scoringVersion; }
    public BigDecimal skillScore() { return skillScore; }
    public boolean skillApplicable() { return skillApplicable; }
    public BigDecimal skillWeight() { return skillWeight; }
    public BigDecimal experienceScore() { return experienceScore; }
    public boolean experienceApplicable() { return experienceApplicable; }
    public BigDecimal experienceWeight() { return experienceWeight; }
    public BigDecimal educationScore() { return educationScore; }
    public boolean educationApplicable() { return educationApplicable; }
    public BigDecimal educationWeight() { return educationWeight; }
    public BigDecimal locationScore() { return locationScore; }
    public boolean locationApplicable() { return locationApplicable; }
    public BigDecimal locationWeight() { return locationWeight; }
    public BigDecimal languageScore() { return languageScore; }
    public boolean languageApplicable() { return languageApplicable; }
    public BigDecimal languageWeight() { return languageWeight; }
    public BigDecimal semanticScore() { return semanticScore; }
    public boolean semanticApplicable() { return semanticApplicable; }
    public BigDecimal semanticWeight() { return semanticWeight; }
    public String componentEvidence() { return componentEvidence; }
    public String explanation() { return explanation; }
    public Instant calculatedAt() { return calculatedAt; }
    public List<MatchSkillDetail> skillDetails() { return List.copyOf(skillDetails); }

    public record SkillDetailData(UUID skillId, String skillName, MatchSkillType matchType) {
        public SkillDetailData {
            Objects.requireNonNull(skillId, "skillId");
            Objects.requireNonNull(skillName, "skillName");
            Objects.requireNonNull(matchType, "matchType");
            if (skillName.isBlank()) throw new IllegalArgumentException("skillName cannot be blank");
        }
    }

    public record StoredComponent(boolean applicable, BigDecimal score, BigDecimal effectiveWeight) {
        public StoredComponent {
            Objects.requireNonNull(effectiveWeight, "effectiveWeight");
        }

        void validate(boolean required) {
            if (required && !applicable) throw new IllegalArgumentException("semantic component must be applicable");
            if (applicable) {
                MatchResult.score(score, "component score");
                if (effectiveWeight.signum() <= 0 || effectiveWeight.compareTo(BigDecimal.ONE) > 0)
                    throw new IllegalArgumentException("applicable component weight must be in (0,1]");
            } else if (score != null || effectiveWeight.signum() != 0) {
                throw new IllegalArgumentException("inapplicable component must have null score and zero weight");
            }
        }
    }
}
