package com.recruitai.matching.service;

import java.math.BigDecimal;
import java.util.Objects;

public record ComponentScore(boolean applicable, BigDecimal score, String evidence) {
    public ComponentScore {
        Objects.requireNonNull(evidence, "evidence");
        if (evidence.isBlank()) throw new IllegalArgumentException("evidence cannot be blank");
        if (applicable) {
            Objects.requireNonNull(score, "score");
            if (score.signum() < 0 || score.compareTo(BigDecimal.valueOf(100)) > 0)
                throw new IllegalArgumentException("score must be between 0 and 100");
        } else if (score != null) {
            throw new IllegalArgumentException("inapplicable score must be null");
        }
    }

    public static ComponentScore applicable(BigDecimal score, String evidence) {
        return new ComponentScore(true, score, evidence);
    }

    public static ComponentScore inapplicable(String evidence) {
        return new ComponentScore(false, null, evidence);
    }
}
