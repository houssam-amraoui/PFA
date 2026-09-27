package com.recruitai.candidate.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;

/** Narrow candidate-module contract used by CV review and matching embedding work. */
public interface CandidateAnalysisProfileAccess {
    AdoptionOutcome adoptReviewedAnalysis(UUID profileId, UUID userId, String authenticatedRole,
            long expectedVersion, UUID analysisId, ProfessionalData professional, Instant changedAt);

    EmbeddingSource requireEmbeddingSource(UUID profileId, UUID analysisId, long profileRevision);
    EmbeddingSource lockEmbeddingSource(UUID profileId, UUID analysisId, long profileRevision);
    Optional<EmbeddingSource> findEmbeddingSource(UUID profileId);
    EmbeddingSourcePage findEmbeddingSources(int page, int size);
    Optional<InitialAdoption> tryAdoptInitialAnalysis(UUID profileId, long expectedProfileVersion,
            UUID analysisId, ProfessionalData professional, Instant changedAt);

    record ProfessionalData(String headline, String summary, BigDecimal totalExperienceYears,
            EducationLevel educationLevel, List<SkillData> skills, List<ExperienceData> experiences,
            List<EducationData> education, List<CertificationData> certifications,
            List<LanguageData> languages) {}
    record SkillData(String name, ProficiencyLevel proficiencyLevel, BigDecimal yearsOfExperience) {}
    record ExperienceData(String jobTitle, String companyName, YearMonth startDate,
            YearMonth endDate, boolean current, String description) {}
    record EducationData(String degree, String fieldOfStudy, String institution,
            EducationLevel level, YearMonth startDate, YearMonth endDate) {}
    record CertificationData(String name, String issuer, LocalDate issueDate,
            LocalDate expirationDate, String credentialUrl) {}
    record LanguageData(String name, LanguageLevel level) {}

    record EmbeddingSource(UUID profileId, UUID sourceAnalysisId, long profileRevision,
            ProfessionalData professional) {}
    record EmbeddingSourcePage(List<EmbeddingSource> items, boolean hasNext) {}
    record AdoptionOutcome(CandidateProfileSnapshot profile, long profileRevision) {}
    record InitialAdoption(long profileVersion, long profileRevision) {}

    record SkillView(UUID id, String name, ProficiencyLevel proficiencyLevel,
            BigDecimal yearsOfExperience, CandidateSkillSource source) {}
    record LanguageView(UUID id, String name, LanguageLevel level) {}
    record ExperienceView(UUID id, String jobTitle, String companyName, YearMonth startDate,
            YearMonth endDate, boolean current, String description) {}
    record EducationView(UUID id, String degree, String fieldOfStudy, String institution,
            EducationLevel level, YearMonth startDate, YearMonth endDate) {}
    record CertificationView(UUID id, String name, String issuer, LocalDate issueDate,
            LocalDate expirationDate, String credentialUrl) {}
    record LocationView(String city, String country) {}
    record ReadinessView(Readiness embedding, Readiness matching, String reasonCode, Instant updatedAt) {}
    record CandidateProfileSnapshot(UUID id, UUID userId, String email, String firstName, String lastName,
            String city, String country, String phone, String headline, String summary,
            BigDecimal totalExperienceYears, EducationLevel educationLevel,
            List<SkillView> skills, List<ExperienceView> experiences, List<EducationView> education,
            List<CertificationView> certifications, List<LanguageView> languages,
            List<String> preferredJobTitles, List<LocationView> preferredLocations,
            Set<WorkMode> preferredWorkModes, Set<ContractType> preferredContractTypes,
            ProfileVisibility profileVisibility, long version, UUID primaryCvId,
            UUID sourceAnalysisId, ReadinessView readiness, Instant updatedAt) {}
}
