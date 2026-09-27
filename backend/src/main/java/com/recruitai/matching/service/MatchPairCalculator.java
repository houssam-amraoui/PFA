package com.recruitai.matching.service;

import com.recruitai.candidate.api.CandidateMatchingAccess.CandidateMatchSource;
import com.recruitai.job.api.JobMatchingAccess.JobMatchSource;
import com.recruitai.matching.entity.MatchResult.SkillDetailData;
import com.recruitai.matching.service.MatchScoreAggregator.MatchComponent;
import java.util.EnumMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
class MatchPairCalculator {
    private final SkillComponentScorer skills; private final ExperienceComponentScorer experience;
    private final EducationComponentScorer education; private final LocationWorkModeComponentScorer location;
    private final LanguageComponentScorer language; private final SemanticSimilarityScorer semantic;
    private final MatchScoreAggregator aggregator; private final MatchUpsertService upserts;

    MatchPairCalculator(SkillComponentScorer skills, ExperienceComponentScorer experience,
            EducationComponentScorer education, LocationWorkModeComponentScorer location,
            LanguageComponentScorer language, SemanticSimilarityScorer semantic,
            MatchScoreAggregator aggregator, MatchUpsertService upserts) {
        this.skills = skills; this.experience = experience; this.education = education; this.location = location;
        this.language = language; this.semantic = semantic; this.aggregator = aggregator; this.upserts = upserts;
    }

    boolean calculate(CandidateMatchSource candidate, JobMatchSource job) {
        var semanticScore = semantic.score(candidate.id(), job.id());
        if (semanticScore.isEmpty()) return false;
        var skillScore = skills.score(candidate.skills().stream().map(item -> item.id()).collect(Collectors.toSet()),
                job.skills().stream().map(item -> new SkillComponentScorer.SkillRequirement(
                        item.id(), item.name(), item.required(), item.weight())).toList());
        var components = new EnumMap<MatchComponent, ComponentScore>(MatchComponent.class);
        components.put(MatchComponent.SKILL, skillScore.component());
        components.put(MatchComponent.EXPERIENCE, experience.score(candidate.totalExperienceYears(), job.minimumExperienceYears()));
        components.put(MatchComponent.EDUCATION, education.score(candidate.educationLevel(), job.educationLevel()));
        components.put(MatchComponent.LOCATION, location.score(job.workMode(), job.city(), job.country(),
                candidate.preferredWorkModes(), candidate.preferredLocations().stream().map(item ->
                        new LocationWorkModeComponentScorer.LocationPreference(item.country(), item.city())).toList()));
        components.put(MatchComponent.LANGUAGE, language.score(candidate.languages().stream().map(item ->
                new LanguageComponentScorer.CandidateLanguage(item.id(), item.level())).toList(),
                job.languages().stream().map(item -> new LanguageComponentScorer.LanguageRequirement(
                        item.id(), item.name(), item.minimumLevel(), item.required())).toList()));
        components.put(MatchComponent.SEMANTIC, semanticScore.get());
        var aggregation = aggregator.aggregate(components);
        var identity = semantic.identity(candidate.id(), job.id()).orElseThrow();
        upserts.upsert(new MatchUpsertService.MatchUpsertCommand(candidate.id(), job.id(),
                candidate.sourceAnalysisId(), candidate.profileRevision(), job.contentRevision(),
                identity.provider(), identity.model(), identity.modelRevision(), identity.dimensions(), aggregation,
                skillScore.details().stream().map(item -> new SkillDetailData(
                        item.skillId(), item.skillName(), item.matchType())).toList()));
        return true;
    }
}
