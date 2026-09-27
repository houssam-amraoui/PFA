package com.recruitai.matching.service;

import com.recruitai.matching.config.MatchScoringProperties;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class MatchScoreAggregator {
    private static final MathContext MATH = MathContext.DECIMAL128;
    private final MatchScoringProperties properties;

    public MatchScoreAggregator(MatchScoringProperties properties) {
        this.properties = properties;
    }

    public AggregationResult aggregate(Map<MatchComponent, ComponentScore> components) {
        Objects.requireNonNull(components, "components");
        if (components.size() != MatchComponent.values().length)
            throw new IllegalArgumentException("all match components are required");
        ComponentScore semantic = Objects.requireNonNull(components.get(MatchComponent.SEMANTIC), "semantic");
        if (!semantic.applicable())
            throw new IllegalArgumentException("semantic component must be applicable");

        BigDecimal applicableBaseTotal = BigDecimal.ZERO;
        for (MatchComponent component : MatchComponent.values()) {
            ComponentScore value = Objects.requireNonNull(components.get(component), component.name());
            if (value.applicable()) applicableBaseTotal = applicableBaseTotal.add(baseWeight(component));
        }
        if (applicableBaseTotal.signum() == 0)
            throw new IllegalArgumentException("at least one component must be applicable");

        EnumMap<MatchComponent, WeightedComponent> weighted = new EnumMap<>(MatchComponent.class);
        BigDecimal total = BigDecimal.ZERO;
        for (MatchComponent component : MatchComponent.values()) {
            ComponentScore value = components.get(component);
            if (!value.applicable()) {
                weighted.put(component, new WeightedComponent(false, null, BigDecimal.ZERO, value.evidence()));
                continue;
            }
            BigDecimal exactWeight = baseWeight(component).divide(applicableBaseTotal, MATH);
            total = total.add(value.score().multiply(exactWeight, MATH), MATH);
            weighted.put(component, new WeightedComponent(true, value.score().setScale(2, RoundingMode.HALF_UP),
                    exactWeight.setScale(10, RoundingMode.HALF_UP), value.evidence()));
        }
        BigDecimal bounded = total.max(BigDecimal.ZERO).min(BigDecimal.valueOf(100))
                .setScale(2, RoundingMode.HALF_UP);
        return new AggregationResult(properties.getVersion(), bounded, weighted);
    }

    private BigDecimal baseWeight(MatchComponent component) {
        return switch (component) {
            case SKILL -> properties.getSkillWeight();
            case EXPERIENCE -> properties.getExperienceWeight();
            case EDUCATION -> properties.getEducationWeight();
            case LOCATION -> properties.getLocationWeight();
            case LANGUAGE -> properties.getLanguageWeight();
            case SEMANTIC -> properties.getSemanticWeight();
        };
    }

    public enum MatchComponent { SKILL, EXPERIENCE, EDUCATION, LOCATION, LANGUAGE, SEMANTIC }

    public record WeightedComponent(boolean applicable, BigDecimal score, BigDecimal effectiveWeight,
            String evidence) {
        public WeightedComponent {
            Objects.requireNonNull(effectiveWeight, "effectiveWeight");
            Objects.requireNonNull(evidence, "evidence");
        }
    }

    public record AggregationResult(String scoringVersion, BigDecimal totalScore,
            Map<MatchComponent, WeightedComponent> components) {
        public AggregationResult {
            Objects.requireNonNull(scoringVersion, "scoringVersion");
            Objects.requireNonNull(totalScore, "totalScore");
            components = Map.copyOf(components);
        }

        public WeightedComponent component(MatchComponent component) {
            return Objects.requireNonNull(components.get(component), component.name());
        }
    }
}
