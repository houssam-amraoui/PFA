package com.recruitai.matching.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "match_skill_details", uniqueConstraints = @UniqueConstraint(
        name = "uq_match_skill_details_match_skill", columnNames = {"match_result_id", "skill_id"}))
public class MatchSkillDetail {
    @Id private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_result_id", nullable = false) private MatchResult matchResult;
    @Column(name = "skill_id", nullable = false) private UUID skillId;
    @Column(name = "skill_name", nullable = false, length = 100) private String skillName;
    @Enumerated(EnumType.STRING) @Column(name = "match_type", nullable = false, length = 32)
    private MatchSkillType matchType;

    protected MatchSkillDetail() {}

    MatchSkillDetail(MatchResult matchResult, UUID skillId, String skillName, MatchSkillType matchType) {
        this.id = UUID.randomUUID();
        this.matchResult = Objects.requireNonNull(matchResult);
        this.skillId = Objects.requireNonNull(skillId);
        this.skillName = requireText(skillName, "skillName");
        this.matchType = Objects.requireNonNull(matchType);
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " cannot be blank");
        return value;
    }

    public UUID id() { return id; }
    public UUID skillId() { return skillId; }
    public String skillName() { return skillName; }
    public MatchSkillType matchType() { return matchType; }

    void update(String skillName, MatchSkillType matchType) {
        this.skillName = requireText(skillName, "skillName");
        this.matchType = Objects.requireNonNull(matchType);
    }
}
