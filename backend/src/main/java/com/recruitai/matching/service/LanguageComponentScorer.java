package com.recruitai.matching.service;

import com.recruitai.candidate.api.LanguageLevel;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class LanguageComponentScorer {
    private static final MathContext MATH = MathContext.DECIMAL128;

    public ComponentScore score(List<CandidateLanguage> candidateLanguages,
            List<LanguageRequirement> requirements) {
        Objects.requireNonNull(candidateLanguages, "candidateLanguages");
        Objects.requireNonNull(requirements, "requirements");
        Map<UUID, LanguageLevel> candidateLevels = new HashMap<>();
        for (CandidateLanguage language : candidateLanguages) {
            Objects.requireNonNull(language, "candidate language");
            if (candidateLevels.put(language.languageId(), language.level()) != null)
                throw new IllegalArgumentException("duplicate candidate language");
        }
        Set<UUID> seen = new HashSet<>();
        List<LanguageRequirement> required = requirements.stream().peek(requirement -> {
            Objects.requireNonNull(requirement, "language requirement");
            if (!seen.add(requirement.languageId()))
                throw new IllegalArgumentException("duplicate language requirement");
        }).filter(LanguageRequirement::required).toList();
        if (required.isEmpty())
            return ComponentScore.inapplicable("The job has no required language minimums.");

        long met = required.stream().filter(requirement -> {
            LanguageLevel actual = candidateLevels.get(requirement.languageId());
            return actual != null && actual.ordinal() >= requirement.minimumLevel().ordinal();
        }).count();
        BigDecimal score = BigDecimal.valueOf(met).multiply(BigDecimal.valueOf(100), MATH)
                .divide(BigDecimal.valueOf(required.size()), MATH);
        return ComponentScore.applicable(score,
                met + " of " + required.size() + " required language minimums are met.");
    }

    public record CandidateLanguage(UUID languageId, LanguageLevel level) {
        public CandidateLanguage {
            Objects.requireNonNull(languageId, "languageId");
            Objects.requireNonNull(level, "level");
        }
    }

    public record LanguageRequirement(UUID languageId, String name, LanguageLevel minimumLevel,
            boolean required) {
        public LanguageRequirement {
            Objects.requireNonNull(languageId, "languageId");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(minimumLevel, "minimumLevel");
            if (name.isBlank()) throw new IllegalArgumentException("name cannot be blank");
        }
    }
}
