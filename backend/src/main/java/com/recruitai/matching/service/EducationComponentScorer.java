package com.recruitai.matching.service;

import com.recruitai.candidate.api.EducationLevel;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

@Component
public class EducationComponentScorer {
    public ComponentScore score(EducationLevel candidateLevel, EducationLevel requiredLevel) {
        if (requiredLevel == null)
            return ComponentScore.inapplicable("The job has no education requirement.");
        if (candidateLevel == null)
            return ComponentScore.applicable(BigDecimal.ZERO, "Candidate education is unknown for an explicit requirement.");
        boolean meets = rank(candidateLevel) >= rank(requiredLevel);
        return ComponentScore.applicable(meets ? BigDecimal.valueOf(100) : BigDecimal.ZERO,
                "Candidate education " + candidateLevel + (meets ? " meets or exceeds " : " is below ")
                        + "the required level " + requiredLevel + ".");
    }

    private static int rank(EducationLevel level) {
        return switch (level) {
            case NONE -> 0;
            case SECONDARY -> 1;
            case ASSOCIATE -> 2;
            case BACHELOR -> 3;
            case MASTER -> 4;
            case DOCTORATE -> 5;
        };
    }
}
