package com.recruitai.cv.dto;

import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.LanguageLevel;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public record CvAnalysisResult(
        String suggestedJobTitle,
        String professionalSummary,
        BigDecimal experienceYears,
        List<String> skills,
        List<EducationResult> education,
        List<ExperienceResult> experiences,
        List<CertificationResult> certifications,
        List<LanguageResult> languages) {

    public record EducationResult(String degree, String fieldOfStudy, String institution,
            EducationLevel level, YearMonth startDate, YearMonth endDate) {}

    public record ExperienceResult(String jobTitle, String companyName, YearMonth startDate,
            YearMonth endDate, Boolean current, String description) {}

    public record CertificationResult(String name, String issuer, LocalDate issueDate,
            LocalDate expirationDate, String credentialUrl) {}

    public record LanguageResult(String name, LanguageLevel level) {}
}
