package com.recruitai.matching.service;

import com.recruitai.matching.entity.MatchResult;
import com.recruitai.matching.entity.MatchSkillType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class MatchExplanationGenerator {
    public String generate(MatchResult result) {
        StringBuilder explanation = new StringBuilder("Overall match: ")
                .append(percent(result.totalScore())).append(".");
        append(explanation, "Skills", result.skillApplicable(), result.skillScore());
        append(explanation, "Experience", result.experienceApplicable(), result.experienceScore());
        append(explanation, "Education", result.educationApplicable(), result.educationScore());
        append(explanation, "Location and work mode", result.locationApplicable(), result.locationScore());
        append(explanation, "Required languages", result.languageApplicable(), result.languageScore());
        append(explanation, "Semantic similarity", result.semanticApplicable(), result.semanticScore());

        List<String> missingRequired = result.skillDetails().stream()
                .filter(detail -> detail.matchType() == MatchSkillType.MISSING_REQUIRED)
                .map(detail -> detail.skillName()).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        if (!missingRequired.isEmpty())
            explanation.append(" Missing required skills: ").append(String.join(", ", missingRequired)).append(".");
        return explanation.toString();
    }

    private static void append(StringBuilder target, String label, boolean applicable, BigDecimal score) {
        if (applicable) target.append(' ').append(label).append(": ").append(percent(score)).append(".");
    }

    private static String percent(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString() + "%";
    }
}
