package com.recruitai.matching.service;

import com.recruitai.matching.entity.MatchSkillType;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class SkillComponentScorer {
    private static final MathContext CALCULATION = MathContext.DECIMAL128;

    public SkillScore score(Set<UUID> candidateSkillIds, List<SkillRequirement> requirements) {
        Objects.requireNonNull(candidateSkillIds, "candidateSkillIds");
        Objects.requireNonNull(requirements, "requirements");
        if (requirements.isEmpty())
            return new SkillScore(ComponentScore.inapplicable("The job has no skill requirements."), List.of());

        validate(requirements);
        BigDecimal requestedWeight = BigDecimal.ZERO;
        BigDecimal matchedWeight = BigDecimal.ZERO;
        int matchedRequired = 0;
        int requiredCount = 0;
        var details = new java.util.ArrayList<SkillDetail>(requirements.size());
        for (SkillRequirement requirement : requirements) {
            BigDecimal effectiveWeight = requirement.required()
                    ? requirement.weight().multiply(BigDecimal.TWO) : requirement.weight();
            requestedWeight = requestedWeight.add(effectiveWeight);
            boolean matched = candidateSkillIds.contains(requirement.skillId());
            if (requirement.required()) requiredCount++;
            if (matched) {
                matchedWeight = matchedWeight.add(effectiveWeight);
                if (requirement.required()) matchedRequired++;
            }
            details.add(new SkillDetail(requirement.skillId(), requirement.skillName(), matched
                    ? MatchSkillType.MATCHED
                    : requirement.required() ? MatchSkillType.MISSING_REQUIRED : MatchSkillType.MISSING_OPTIONAL));
        }
        BigDecimal score = matchedWeight.multiply(BigDecimal.valueOf(100))
                .divide(requestedWeight, CALCULATION);
        String evidence = "Matched " + matchedRequired + " of " + requiredCount
                + " required skills; required requirements count twice their configured weight.";
        return new SkillScore(ComponentScore.applicable(score, evidence), List.copyOf(details));
    }

    private static void validate(List<SkillRequirement> requirements) {
        Set<UUID> ids = new HashSet<>();
        BigDecimal minimumRequired = null;
        BigDecimal maximumOptional = null;
        for (SkillRequirement requirement : requirements) {
            Objects.requireNonNull(requirement, "requirement");
            if (!ids.add(requirement.skillId())) throw new IllegalArgumentException("duplicate skill requirement");
            if (requirement.weight().signum() <= 0
                    || requirement.weight().compareTo(BigDecimal.valueOf(100)) > 0)
                throw new IllegalArgumentException("skill requirement weight must be in (0,100]");
            BigDecimal effective = requirement.required()
                    ? requirement.weight().multiply(BigDecimal.TWO) : requirement.weight();
            if (requirement.required())
                minimumRequired = minimumRequired == null || effective.compareTo(minimumRequired) < 0 ? effective : minimumRequired;
            else
                maximumOptional = maximumOptional == null || effective.compareTo(maximumOptional) > 0 ? effective : maximumOptional;
        }
        if (minimumRequired != null && maximumOptional != null
                && minimumRequired.compareTo(maximumOptional) <= 0)
            throw new IllegalArgumentException("every required effective weight must exceed every optional weight");
    }

    public record SkillRequirement(UUID skillId, String skillName, boolean required, BigDecimal weight) {
        public SkillRequirement {
            Objects.requireNonNull(skillId, "skillId");
            Objects.requireNonNull(skillName, "skillName");
            Objects.requireNonNull(weight, "weight");
            if (skillName.isBlank()) throw new IllegalArgumentException("skillName cannot be blank");
        }
    }

    public record SkillDetail(UUID skillId, String skillName, MatchSkillType matchType) {}
    public record SkillScore(ComponentScore component, List<SkillDetail> details) {}
}
