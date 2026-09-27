package com.recruitai.matching.dto;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.Readiness;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.job.api.JobStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import com.recruitai.candidate.api.ProficiencyLevel;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.CandidateSkillSource;
import java.util.List;
import java.util.UUID;

public final class MatchingDtos {
    private MatchingDtos() {}
    public record ScoreComponent(boolean applicable, BigDecimal score, BigDecimal effectiveWeight, String evidence) {}
    public record Components(ScoreComponent skills, ScoreComponent experience, ScoreComponent education,
            ScoreComponent locationAndWorkMode, ScoreComponent language, ScoreComponent semantic) {}
    public record SkillView(UUID id, String name) {}
    public record MatchScore(UUID id, BigDecimal totalScore, Components components,
            List<SkillView> matchedSkills, List<SkillView> missingRequiredSkills,
            List<SkillView> missingOptionalSkills, String explanation, Instant calculatedAt,
            boolean stale, UUID sourceCvId, UUID sourceAnalysisId, long profileRevision,
            long jobRevision, String scoringVersion) {}
    public record MatchAvailability(Readiness state, String reasonCode, MatchScore score) {}
    public record CompanyCard(UUID id, String name, String logoUrl) {}
    public record Eligibility(boolean canApply, String reasonCode) {}
    public record JobCard(UUID id, String title, CompanyCard company, String city, String country,
            WorkMode workMode, ContractType contractType, BigDecimal minimumExperienceYears,
            JobStatus status, Instant applicationDeadline, Instant publishedAt,
            Eligibility eligibility, Boolean favorite) {}
    public record Recommendation(UUID id, JobCard job, MatchAvailability match) {}
    public record CandidateSummary(UUID id, String displayName, String headline, String city,
            String country, BigDecimal totalExperienceYears, EducationLevel educationLevel) {}
    public record LatestApplication(UUID id, String status) {}
    public record CandidateMatchCard(UUID id, CandidateSummary candidate, MatchAvailability match,
            LatestApplication latestApplication) {}
    public record ProfessionalSkill(UUID id,String name,ProficiencyLevel proficiencyLevel,
            BigDecimal yearsOfExperience,CandidateSkillSource source) {}
    public record ProfessionalLanguage(UUID id,String name,LanguageLevel level) {}
    public record ProfessionalExperience(UUID id,String jobTitle,String companyName,YearMonth startDate,
            YearMonth endDate,boolean current,String description) {}
    public record ProfessionalEducation(UUID id,String degree,String fieldOfStudy,String institution,
            EducationLevel level,YearMonth startDate,YearMonth endDate) {}
    public record ProfessionalCertification(UUID id,String name,String issuer,LocalDate issueDate,
            LocalDate expirationDate,String credentialUrl) {}
    public record ProfessionalView(String headline,String summary,BigDecimal totalExperienceYears,
            EducationLevel educationLevel,List<ProfessionalSkill> skills,List<ProfessionalExperience> experiences,
            List<ProfessionalEducation> education,List<ProfessionalCertification> certifications,
            List<ProfessionalLanguage> languages) {}
    public record ProfessionalDiscovery(UUID id, String displayName, String city,
            String country, ProfessionalView professional) {}
    public record CvAccess(boolean canDownload, UUID cvId, UUID applicationId) {}
    public record CandidateMatchDetail(ProfessionalDiscovery candidate, MatchAvailability match,
            LatestApplication latestApplication, CvAccess cvAccess) {}
    public record ReadinessView(Readiness embedding, Readiness matching, String reasonCode, Instant updatedAt) {}
    public record Ranking<T>(List<T> items, int page, int size, long totalElements, int totalPages,
            ReadinessView readiness, long eligibleCount, long scoredCount, long staleCount,
            long unscoredCount, Instant asOf) {}
}
