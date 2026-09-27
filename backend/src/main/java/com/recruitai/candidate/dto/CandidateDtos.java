package com.recruitai.candidate.dto;

import com.recruitai.candidate.api.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public final class CandidateDtos {
    private CandidateDtos() {}

    public record SkillInput(@NotBlank @Size(max = 100) String name, ProficiencyLevel proficiencyLevel,
            @DecimalMin("0.0") @DecimalMax("80.0") @Digits(integer = 2, fraction = 2) BigDecimal yearsOfExperience) {}
    public record LanguageInput(@NotBlank @Size(max = 100) String name, @NotNull LanguageLevel level) {}
    public record ExperienceInput(@NotBlank @Size(max = 200) String jobTitle,
            @NotBlank @Size(max = 200) String companyName, @NotNull YearMonth startDate,
            YearMonth endDate, boolean current, @Size(max = 10000) String description) {}
    public record EducationInput(@NotBlank @Size(max = 200) String degree,
            @Size(max = 200) String fieldOfStudy, @NotBlank @Size(max = 200) String institution,
            EducationLevel level, YearMonth startDate, YearMonth endDate) {}
    public record CertificationInput(@NotBlank @Size(max = 200) String name,
            @Size(max = 200) String issuer, LocalDate issueDate, LocalDate expirationDate,
            @Size(max = 2048) String credentialUrl) {}
    public record LocationInput(@Size(max = 100) String city,
            @NotBlank @Pattern(regexp = "[A-Z]{2}") String country) {}

    public record UpdateCandidateProfileRequest(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @Size(max = 100) String city,
            @Pattern(regexp = "[A-Z]{2}") String country,
            @Size(max = 30) String phone,
            @Size(max = 200) String headline,
            @Size(max = 5000) String summary,
            @DecimalMin("0.0") @DecimalMax("80.0") @Digits(integer = 2, fraction = 2) BigDecimal totalExperienceYears,
            EducationLevel educationLevel,
            @NotNull @Size(max = 100) List<@Valid SkillInput> skills,
            @NotNull @Size(max = 50) List<@Valid ExperienceInput> experiences,
            @NotNull @Size(max = 30) List<@Valid EducationInput> education,
            @NotNull @Size(max = 50) List<@Valid CertificationInput> certifications,
            @NotNull @Size(max = 30) List<@Valid LanguageInput> languages,
            @NotNull @Size(max = 20) List<@NotBlank @Size(max = 200) String> preferredJobTitles,
            @NotNull @Size(max = 20) List<@Valid LocationInput> preferredLocations,
            @NotNull @Size(max = 20) Set<@NotNull WorkMode> preferredWorkModes,
            @NotNull @Size(max = 20) Set<@NotNull ContractType> preferredContractTypes,
            @NotNull ProfileVisibility profileVisibility,
            @PositiveOrZero long version) {}

    public record SkillView(UUID id, String name, ProficiencyLevel proficiencyLevel,
            BigDecimal yearsOfExperience, CandidateSkillSource source) {}
    public record LanguageView(UUID id, String name, LanguageLevel level) {}
    public record ExperienceView(UUID id, String jobTitle, String companyName, YearMonth startDate,
            YearMonth endDate, boolean current, String description) {}
    public record EducationView(UUID id, String degree, String fieldOfStudy, String institution,
            EducationLevel level, YearMonth startDate, YearMonth endDate) {}
    public record CertificationView(UUID id, String name, String issuer, LocalDate issueDate,
            LocalDate expirationDate, String credentialUrl) {}
    public record LocationView(String city, String country) {}
    public record ReadinessView(Readiness embedding, Readiness matching, String reasonCode, Instant updatedAt) {}

    public record CandidateProfileView(
            UUID id, UUID userId, String email, String firstName, String lastName,
            String city, String country, String phone, String headline, String summary,
            BigDecimal totalExperienceYears, EducationLevel educationLevel,
            List<SkillView> skills, List<ExperienceView> experiences, List<EducationView> education,
            List<CertificationView> certifications, List<LanguageView> languages,
            List<String> preferredJobTitles, List<LocationView> preferredLocations,
            Set<WorkMode> preferredWorkModes, Set<ContractType> preferredContractTypes,
            ProfileVisibility profileVisibility, long version, UUID primaryCvId,
            UUID sourceAnalysisId, ReadinessView readiness, Instant updatedAt) {}
}
