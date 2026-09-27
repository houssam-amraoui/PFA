package com.recruitai.candidate.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Immutable candidate data exposed specifically to the matching module. */
public interface CandidateMatchingAccess {
    Optional<CandidateMatchSource> findOwned(UUID userId, String authenticatedRole);
    Optional<CandidateMatchSource> findById(UUID profileId);
    CandidateMatchSourcePage findAnalyzed(int page, int size);

    record CandidateMatchSource(UUID id, UUID userId, String displayName, String headline, String summary,
            String city, String country, BigDecimal totalExperienceYears,
            EducationLevel educationLevel, ProfileVisibility visibility, boolean accountEnabled,
            long profileRevision, UUID sourceAnalysisId, List<CandidateSkillRef> skills,
            List<ExperienceRef> experiences, List<EducationRef> education,
            List<CertificationRef> certifications, List<CandidateLanguageRef> languages, Set<WorkMode> preferredWorkModes,
            List<Location> preferredLocations, Instant updatedAt) {}
    record CandidateSkillRef(UUID id, String name, ProficiencyLevel proficiencyLevel,
            BigDecimal yearsOfExperience, CandidateSkillSource source) {}
    record CandidateLanguageRef(UUID id, String name, LanguageLevel level) {}
    record ExperienceRef(UUID id, String jobTitle, String companyName, YearMonth startDate,
            YearMonth endDate, boolean current, String description) {}
    record EducationRef(UUID id, String degree, String fieldOfStudy, String institution,
            EducationLevel level, YearMonth startDate, YearMonth endDate) {}
    record CertificationRef(UUID id, String name, String issuer, LocalDate issueDate,
            LocalDate expirationDate, String credentialUrl) {}
    record Location(String country, String city) {}
    record CandidateMatchSourcePage(List<CandidateMatchSource> items, boolean hasNext) {}
}
