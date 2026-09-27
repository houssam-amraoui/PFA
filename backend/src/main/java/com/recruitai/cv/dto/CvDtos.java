package com.recruitai.cv.dto;

import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.ProficiencyLevel;
import com.recruitai.candidate.api.Readiness;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

public final class CvDtos {
    private CvDtos() {}

    public record UploadPolicy(long maxBytes, List<String> acceptedMimeTypes,
                               List<String> acceptedExtensions) {}
    public record AnalysisSummary(UUID id, int attempt, String status, Instant createdAt,
                                  Instant startedAt, Instant completedAt) {}
    public record Capabilities(boolean canDownload, boolean canSetPrimary, boolean canReanalyze,
                               boolean canDelete, String deleteBlockedReason) {}
    public record CvView(UUID id, long version, String originalFilename, String mimeType,
                         long sizeBytes, Instant uploadedAt, boolean primary, String deletionState,
                         AnalysisSummary latestAnalysis, UUID lastCompletedAnalysisId,
                         Capabilities capabilities) {}
    public record PageResponse<T>(List<T> items, int page, int size,
                                  long totalElements, int totalPages) {}
    public record PrimaryRequest(@NotNull Boolean primary, @NotNull @PositiveOrZero Long version,
                                 @NotNull @PositiveOrZero Long profileVersion) {}
    public record PrimaryResponse(CvView cv, long profileVersion) {}
    public record ReanalysisRequest(@NotNull @PositiveOrZero Long version) {}
    public record CorrectionRequest(@NotNull UUID analysisId,
                                    @NotNull @PositiveOrZero Long profileVersion,
                                    @NotNull @Valid ProfessionalInput professional) {}

    public record SkillInput(@NotBlank @Size(max = 100) String name,
                             ProficiencyLevel proficiencyLevel,
                             @DecimalMin("0.0") @DecimalMax("80.0") @Digits(integer = 2, fraction = 2)
                             BigDecimal yearsOfExperience) {}
    public record LanguageInput(@NotBlank @Size(max = 100) String name,
                                @NotNull LanguageLevel level) {}
    public record ExperienceInput(@NotBlank @Size(max = 200) String jobTitle,
                                  @NotBlank @Size(max = 200) String companyName,
                                  @NotNull YearMonth startDate, YearMonth endDate,
                                  boolean current, @Size(max = 10000) String description) {}
    public record EducationInput(@NotBlank @Size(max = 200) String degree,
                                 @Size(max = 200) String fieldOfStudy,
                                 @NotBlank @Size(max = 200) String institution,
                                 EducationLevel level, YearMonth startDate, YearMonth endDate) {}
    public record CertificationInput(@NotBlank @Size(max = 200) String name,
                                     @Size(max = 200) String issuer, LocalDate issueDate,
                                     LocalDate expirationDate, @Size(max = 2048) String credentialUrl) {}
    public record ProfessionalInput(@Size(max = 200) String headline,
                                    @Size(max = 5000) String summary,
                                    @DecimalMin("0.0") @DecimalMax("80.0") @Digits(integer = 2, fraction = 2)
                                    BigDecimal totalExperienceYears,
                                    EducationLevel educationLevel,
                                    @NotNull @Size(max = 100) List<@Valid SkillInput> skills,
                                    @NotNull @Size(max = 50) List<@Valid ExperienceInput> experiences,
                                    @NotNull @Size(max = 30) List<@Valid EducationInput> education,
                                    @NotNull @Size(max = 50) List<@Valid CertificationInput> certifications,
                                    @NotNull @Size(max = 30) List<@Valid LanguageInput> languages) {}
    public record AnalysisFailure(String code, String message, boolean retryable) {}
    public record ReadinessView(Readiness embedding, Readiness matching, String reasonCode, Instant updatedAt) {}
    public record AnalysisView(UUID id, int attempt, String status, Instant createdAt,
                               Instant startedAt, Instant completedAt, UUID cvId,
                               ProfessionalInput result, AnalysisFailure failure,
                               Long importedProfileVersion, ReadinessView readiness) {}
    public record AnalysisReview(AnalysisView latest, AnalysisView lastCompleted,
                                 long profileVersion, UUID sourceAnalysisId) {}
}
