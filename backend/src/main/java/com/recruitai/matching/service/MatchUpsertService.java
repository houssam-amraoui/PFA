package com.recruitai.matching.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.matching.entity.MatchResult;
import com.recruitai.matching.entity.MatchResult.SkillDetailData;
import com.recruitai.matching.repository.MatchResultRepository;
import com.recruitai.matching.service.MatchScoreAggregator.AggregationResult;
import com.recruitai.matching.service.MatchScoreAggregator.MatchComponent;
import com.recruitai.matching.service.MatchScoreAggregator.WeightedComponent;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchUpsertService {
    private final MatchResultRepository matches;
    private final MatchExplanationGenerator explanations;
    private final ObjectMapper objectMapper;
    private final EntityManager entityManager;
    private final Clock clock;

    public MatchUpsertService(MatchResultRepository matches, MatchExplanationGenerator explanations,
            ObjectMapper objectMapper, EntityManager entityManager, Clock clock) {
        this.matches = matches; this.explanations = explanations; this.objectMapper = objectMapper;
        this.entityManager = entityManager; this.clock = clock;
    }

    @Transactional
    public MatchResult upsert(MatchUpsertCommand command) {
        Objects.requireNonNull(command, "command");
        lockPair(command.candidateProfileId(), command.jobId());
        Instant calculatedAt = clock.instant();
        String evidence = evidenceJson(command.aggregation());
        var existing = matches.lockByCandidateProfileIdAndJobId(command.candidateProfileId(), command.jobId());
        MatchResult result = existing.orElseGet(() -> new MatchResult(
                        command.candidateProfileId(), command.jobId(), command.sourceAnalysisId(),
                        command.profileRevision(), command.jobRevision(), command.provider(), command.model(),
                        command.modelRevision(), command.dimensions(), command.aggregation().scoringVersion(),
                        command.aggregation().totalScore(), stored(command, MatchComponent.SKILL),
                        stored(command, MatchComponent.EXPERIENCE), stored(command, MatchComponent.EDUCATION),
                        stored(command, MatchComponent.LOCATION), stored(command, MatchComponent.LANGUAGE),
                        stored(command, MatchComponent.SEMANTIC), evidence, "Explanation pending", calculatedAt));
        if (existing.isPresent()) {
            result.replace(command.sourceAnalysisId(), command.profileRevision(), command.jobRevision(),
                    command.provider(), command.model(), command.modelRevision(), command.dimensions(),
                    command.aggregation().scoringVersion(), command.aggregation().totalScore(),
                    stored(command, MatchComponent.SKILL), stored(command, MatchComponent.EXPERIENCE),
                    stored(command, MatchComponent.EDUCATION), stored(command, MatchComponent.LOCATION),
                    stored(command, MatchComponent.LANGUAGE), stored(command, MatchComponent.SEMANTIC),
                    evidence, calculatedAt);
        }
        result.replaceSkillDetails(command.skillDetails());
        result.setExplanation(explanations.generate(result));
        return matches.save(result);
    }

    private void lockPair(UUID candidateProfileId, UUID jobId) {
        entityManager.createNativeQuery("select pg_advisory_xact_lock(hashtext(cast(?1 as text)), hashtext(cast(?2 as text)))")
                .setParameter(1, candidateProfileId).setParameter(2, jobId).getSingleResult();
    }

    private MatchResult.StoredComponent stored(MatchUpsertCommand command, MatchComponent component) {
        WeightedComponent value = command.aggregation().component(component);
        return new MatchResult.StoredComponent(value.applicable(), value.score(), value.effectiveWeight());
    }

    private String evidenceJson(AggregationResult aggregation) {
        Map<String, Object> root = new LinkedHashMap<>();
        for (MatchComponent component : MatchComponent.values()) {
            WeightedComponent value = aggregation.component(component);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("applicable", value.applicable()); item.put("score", value.score());
            item.put("effectiveWeight", value.effectiveWeight()); item.put("evidence", value.evidence());
            root.put(component.name().toLowerCase(java.util.Locale.ROOT), item);
        }
        try {
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Match evidence could not be serialized", exception);
        }
    }

    public record MatchUpsertCommand(UUID candidateProfileId, UUID jobId, UUID sourceAnalysisId,
            long profileRevision, long jobRevision, String provider, String model,
            String modelRevision, int dimensions, AggregationResult aggregation,
            List<SkillDetailData> skillDetails) {
        public MatchUpsertCommand {
            Objects.requireNonNull(candidateProfileId, "candidateProfileId");
            Objects.requireNonNull(jobId, "jobId");
            Objects.requireNonNull(sourceAnalysisId, "sourceAnalysisId");
            Objects.requireNonNull(provider, "provider"); Objects.requireNonNull(model, "model");
            Objects.requireNonNull(modelRevision, "modelRevision");
            Objects.requireNonNull(aggregation, "aggregation");
            skillDetails = List.copyOf(skillDetails);
        }
    }
}
