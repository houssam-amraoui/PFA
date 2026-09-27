package com.recruitai.matching.service;

import com.recruitai.matching.entity.MatchResult;
import com.recruitai.matching.entity.MatchSkillType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MatchExplanationGeneratorTest {
    @Test
    void derivesExplanationFromPersistableComponentsAndSkillDetails() {
        var result = new MatchResult(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                1, 2, "provider", "model", "revision", 3, "v1", new BigDecimal("82.50"),
                component("80", "0.45"), component("100", "0.20"), component("100", "0.10"),
                component("0", "0.10"), inapplicable(), component("75", "0.15"),
                "{}", "placeholder", Instant.parse("2026-01-01T00:00:00Z"));
        result.addSkillDetail(UUID.randomUUID(), "Kubernetes", MatchSkillType.MISSING_REQUIRED);

        String explanation = new MatchExplanationGenerator().generate(result);

        assertThat(explanation).contains("Overall match: 82.50%", "Skills: 80.00%",
                "Location and work mode: 0.00%", "Missing required skills: Kubernetes")
                .doesNotContain("Required languages");
    }

    private static MatchResult.StoredComponent component(String score, String weight) {
        return new MatchResult.StoredComponent(true, new BigDecimal(score), new BigDecimal(weight));
    }

    private static MatchResult.StoredComponent inapplicable() {
        return new MatchResult.StoredComponent(false, null, BigDecimal.ZERO);
    }
}
