package com.recruitai.matching.service;

import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.matching.config.MatchScoringProperties;
import com.recruitai.matching.entity.MatchSkillType;
import com.recruitai.matching.service.LanguageComponentScorer.CandidateLanguage;
import com.recruitai.matching.service.LanguageComponentScorer.LanguageRequirement;
import com.recruitai.matching.service.LocationWorkModeComponentScorer.LocationPreference;
import com.recruitai.matching.service.MatchScoreAggregator.MatchComponent;
import com.recruitai.matching.service.SkillComponentScorer.SkillRequirement;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MatchingComponentScorersTest {
    @Test
    void weightsRequiredSkillsTwiceAndClassifiesAllRequirements() {
        UUID java = UUID.randomUUID();
        UUID spring = UUID.randomUUID();
        UUID docker = UUID.randomUUID();
        var result = new SkillComponentScorer().score(Set.of(java, docker), List.of(
                new SkillRequirement(java, "Java", true, BigDecimal.ONE),
                new SkillRequirement(spring, "Spring", true, BigDecimal.ONE),
                new SkillRequirement(docker, "Docker", false, BigDecimal.ONE)));

        assertThat(result.component().score()).isEqualByComparingTo("60");
        assertThat(result.details()).extracting(detail -> detail.matchType())
                .containsExactly(MatchSkillType.MATCHED, MatchSkillType.MISSING_REQUIRED, MatchSkillType.MATCHED);
    }

    @Test
    void capsExperienceAndDocumentsMissingDataRules() {
        var scorer = new ExperienceComponentScorer();

        assertThat(scorer.score(new BigDecimal("8"), new BigDecimal("5")).score()).isEqualByComparingTo("100");
        assertThat(scorer.score(null, new BigDecimal("5")).score()).isEqualByComparingTo("0");
        assertThat(scorer.score(null, BigDecimal.ZERO).score()).isEqualByComparingTo("100");
        assertThat(scorer.score(new BigDecimal("3"), null).applicable()).isFalse();
    }

    @Test
    void usesExplicitEducationOrderingAndUnknownCandidateRule() {
        var scorer = new EducationComponentScorer();

        assertThat(scorer.score(EducationLevel.MASTER, EducationLevel.BACHELOR).score())
                .isEqualByComparingTo("100");
        assertThat(scorer.score(EducationLevel.ASSOCIATE, EducationLevel.BACHELOR).score())
                .isEqualByComparingTo("0");
        assertThat(scorer.score(null, EducationLevel.BACHELOR).score()).isEqualByComparingTo("0");
        assertThat(scorer.score(EducationLevel.BACHELOR, null).applicable()).isFalse();
    }

    @Test
    void acceptsRemoteWorkAcrossLocationMismatchAndTreatsEmptyPreferencesAsUnrestricted() {
        var scorer = new LocationWorkModeComponentScorer();

        assertThat(scorer.score(WorkMode.REMOTE, "Paris", "FR", Set.of(WorkMode.REMOTE),
                List.of(new LocationPreference("MA", "Casablanca"))).score()).isEqualByComparingTo("100");
        assertThat(scorer.score(WorkMode.ONSITE, "Paris", "FR", Set.of(WorkMode.ONSITE), List.of()).score())
                .isEqualByComparingTo("100");
        assertThat(scorer.score(WorkMode.ONSITE, "Paris", "FR", Set.of(WorkMode.ONSITE),
                List.of(new LocationPreference("MA", "Casablanca"))).score()).isEqualByComparingTo("0");
        assertThat(scorer.score(null, null, null, Set.of(), List.of()).applicable()).isFalse();
    }

    @Test
    void scoresOnlyRequiredLanguagesUsingExplicitLevelOrder() {
        UUID english = UUID.randomUUID(); UUID french = UUID.randomUUID(); UUID spanish = UUID.randomUUID();
        var result = new LanguageComponentScorer().score(List.of(
                new CandidateLanguage(english, LanguageLevel.ADVANCED),
                new CandidateLanguage(french, LanguageLevel.BEGINNER)), List.of(
                new LanguageRequirement(english, "English", LanguageLevel.INTERMEDIATE, true),
                new LanguageRequirement(french, "French", LanguageLevel.ADVANCED, true),
                new LanguageRequirement(spanish, "Spanish", LanguageLevel.NATIVE, false)));

        assertThat(result.score()).isEqualByComparingTo("50");
        assertThat(new LanguageComponentScorer().score(List.of(), List.of(
                new LanguageRequirement(spanish, "Spanish", LanguageLevel.NATIVE, false))).applicable()).isFalse();
    }

    @Test
    void redistributesConfiguredWeightsAndBoundsRoundedTotal() {
        MatchScoringProperties properties = new MatchScoringProperties();
        var result = new MatchScoreAggregator(properties).aggregate(Map.of(
                MatchComponent.SKILL, ComponentScore.applicable(new BigDecimal("100"), "skills"),
                MatchComponent.EXPERIENCE, ComponentScore.inapplicable("none"),
                MatchComponent.EDUCATION, ComponentScore.inapplicable("none"),
                MatchComponent.LOCATION, ComponentScore.inapplicable("none"),
                MatchComponent.LANGUAGE, ComponentScore.inapplicable("none"),
                MatchComponent.SEMANTIC, ComponentScore.applicable(new BigDecimal("50"), "semantic")));

        assertThat(result.totalScore()).isEqualByComparingTo("90.91");
        assertThat(result.component(MatchComponent.SKILL).effectiveWeight()).isEqualByComparingTo("0.8181818182");
        assertThat(result.component(MatchComponent.SEMANTIC).effectiveWeight()).isEqualByComparingTo("0.1818181818");
        assertThat(result.component(MatchComponent.EXPERIENCE).effectiveWeight()).isZero();
    }

    @Test
    void clampsSemanticSimilarityBeforeNormalizing() {
        assertThat(SemanticSimilarityScorer.fromCosineSimilarity(1.25d).score()).isEqualByComparingTo("100");
        assertThat(SemanticSimilarityScorer.fromCosineSimilarity(-0.25d).score()).isEqualByComparingTo("0");
    }
}
