package com.recruitai.matching.api;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.Readiness;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.job.api.JobStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Bounded stored recommendation summary exposed to dashboard composition. */
public interface MatchingDashboardAccess {
    Summary candidate(UUID userId, String authenticatedRole, int limit);

    record Summary(DashboardReadiness readiness, long scoredCount, List<DashboardRecommendation> top) {}
    record DashboardReadiness(Readiness embedding, Readiness matching, String reasonCode, Instant updatedAt) {}
    record DashboardRecommendation(UUID id, DashboardJob job, DashboardMatchAvailability match) {}
    record DashboardJob(UUID id, String title, DashboardCompany company, String city, String country,
                   WorkMode workMode, ContractType contractType, BigDecimal minimumExperienceYears,
                   JobStatus status, Instant applicationDeadline, Instant publishedAt,
                   DashboardEligibility eligibility, Boolean favorite) {}
    record DashboardCompany(UUID id, String name, String logoUrl) {}
    record DashboardEligibility(boolean canApply, String reasonCode) {}
    record DashboardMatchAvailability(Readiness state, String reasonCode, DashboardMatchScore score) {}
    record DashboardMatchScore(UUID id, BigDecimal totalScore, DashboardComponents components,
                      List<DashboardSkill> matchedSkills, List<DashboardSkill> missingRequiredSkills,
                      List<DashboardSkill> missingOptionalSkills, String explanation, Instant calculatedAt,
                      boolean stale, UUID sourceCvId, UUID sourceAnalysisId, long profileRevision,
                      long jobRevision, String scoringVersion) {}
    record DashboardComponents(DashboardScoreComponent skills, DashboardScoreComponent experience,
                      DashboardScoreComponent education, DashboardScoreComponent locationAndWorkMode,
                      DashboardScoreComponent language, DashboardScoreComponent semantic) {}
    record DashboardScoreComponent(boolean applicable, BigDecimal score, BigDecimal effectiveWeight, String evidence) {}
    record DashboardSkill(UUID id, String name) {}
}
