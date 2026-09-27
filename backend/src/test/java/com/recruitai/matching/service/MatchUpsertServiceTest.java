package com.recruitai.matching.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.matching.config.MatchScoringProperties;
import com.recruitai.matching.entity.MatchResult;
import com.recruitai.matching.entity.MatchResult.SkillDetailData;
import com.recruitai.matching.entity.MatchSkillType;
import com.recruitai.matching.repository.MatchResultRepository;
import com.recruitai.matching.service.MatchScoreAggregator.MatchComponent;
import com.recruitai.matching.service.MatchUpsertService.MatchUpsertCommand;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MatchUpsertServiceTest {
    @Test
    void createsThenUpdatesTheSameAggregateAndRegeneratesExplanation() {
        MatchResultRepository repository = mock(MatchResultRepository.class);
        EntityManager entityManager = mock(EntityManager.class);
        Query lockQuery = mock(Query.class);
        when(entityManager.createNativeQuery(any(String.class))).thenReturn(lockQuery);
        when(lockQuery.setParameter(any(Integer.class), any())).thenReturn(lockQuery);
        when(lockQuery.getSingleResult()).thenReturn(null);
        when(repository.save(any(MatchResult.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var aggregation = new MatchScoreAggregator(new MatchScoringProperties()).aggregate(Map.of(
                MatchComponent.SKILL, ComponentScore.applicable(new BigDecimal("50"), "skills"),
                MatchComponent.EXPERIENCE, ComponentScore.applicable(new BigDecimal("100"), "experience"),
                MatchComponent.EDUCATION, ComponentScore.inapplicable("none"),
                MatchComponent.LOCATION, ComponentScore.applicable(new BigDecimal("100"), "location"),
                MatchComponent.LANGUAGE, ComponentScore.inapplicable("none"),
                MatchComponent.SEMANTIC, ComponentScore.applicable(new BigDecimal("80"), "semantic")));
        var service = new MatchUpsertService(repository, new MatchExplanationGenerator(), new ObjectMapper(),
                entityManager, Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC));
        UUID profile = UUID.randomUUID(); UUID job = UUID.randomUUID(); UUID analysis = UUID.randomUUID();
        UUID skill = UUID.randomUUID();
        var firstCommand = command(profile, job, analysis, aggregation,
                List.of(new SkillDetailData(skill, "Java", MatchSkillType.MISSING_REQUIRED)));
        when(repository.lockByCandidateProfileIdAndJobId(profile, job)).thenReturn(Optional.empty());

        MatchResult first = service.upsert(firstCommand);
        UUID originalId = first.id();
        assertThat(first.explanation()).contains("Missing required skills: Java");

        when(repository.lockByCandidateProfileIdAndJobId(profile, job)).thenReturn(Optional.of(first));
        MatchResult second = service.upsert(command(profile, job, analysis, aggregation,
                List.of(new SkillDetailData(skill, "Java", MatchSkillType.MATCHED))));

        assertThat(second.id()).isEqualTo(originalId);
        assertThat(second.explanation()).doesNotContain("Missing required skills");
        assertThat(second.skillDetails()).singleElement()
                .extracting(detail -> detail.matchType()).isEqualTo(MatchSkillType.MATCHED);
    }

    private static MatchUpsertCommand command(UUID profile, UUID job, UUID analysis,
            MatchScoreAggregator.AggregationResult aggregation, List<SkillDetailData> details) {
        return new MatchUpsertCommand(profile, job, analysis, 1, 1, "provider", "model", "revision", 3,
                aggregation, details);
    }
}
