package com.recruitai.matching.service;

import java.math.BigDecimal;
import java.math.MathContext;
import org.springframework.stereotype.Component;

@Component
public class ExperienceComponentScorer {
    public ComponentScore score(BigDecimal candidateYears, BigDecimal requiredYears) {
        nonnegative(candidateYears, "candidateYears");
        nonnegative(requiredYears, "requiredYears");
        if (requiredYears == null)
            return ComponentScore.inapplicable("The job has no experience requirement.");
        if (requiredYears.signum() == 0)
            return ComponentScore.applicable(BigDecimal.valueOf(100), "The job explicitly requires zero years of experience.");
        if (candidateYears == null)
            return ComponentScore.applicable(BigDecimal.ZERO, "Candidate experience is unknown for an explicit requirement.");
        BigDecimal ratio = candidateYears.divide(requiredYears, MathContext.DECIMAL128);
        BigDecimal score = ratio.min(BigDecimal.ONE).multiply(BigDecimal.valueOf(100));
        return ComponentScore.applicable(score, "Candidate has " + candidateYears.toPlainString()
                + " years against " + requiredYears.toPlainString() + " required years; excess experience is not penalized.");
    }

    private static void nonnegative(BigDecimal value, String name) {
        if (value != null && value.signum() < 0) throw new IllegalArgumentException(name + " cannot be negative");
    }
}
