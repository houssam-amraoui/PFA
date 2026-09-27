package com.recruitai.job.dto;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.Readiness;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.job.api.JobAction;
import com.recruitai.job.api.JobStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class JobDtos {
    private JobDtos() {}

    public record JobSkillInput(@NotBlank @Size(max = 100) String name, boolean required,
            @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("100")
            @Digits(integer = 3, fraction = 2) BigDecimal weight) {}

    public record JobLanguageInput(@NotBlank @Size(max = 100) String name,
            @NotNull LanguageLevel minimumLevel, boolean required) {}

    public interface JobInput {
        String title();
        String description();
        String city();
        String country();
        WorkMode workMode();
        ContractType contractType();
        BigDecimal minimumExperienceYears();
        EducationLevel educationLevel();
        Instant applicationDeadline();
        List<JobSkillInput> skills();
        List<JobLanguageInput> languages();
    }

    public record CreateJobRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 10000) String description,
            @Size(max = 100) String city,
            @Pattern(regexp = "[A-Z]{2}") String country,
            WorkMode workMode,
            ContractType contractType,
            @DecimalMin("0") @DecimalMax("80") @Digits(integer = 2, fraction = 2)
            BigDecimal minimumExperienceYears,
            EducationLevel educationLevel,
            Instant applicationDeadline,
            @NotNull @Size(max = 100) List<@NotNull @Valid JobSkillInput> skills,
            @NotNull @Size(max = 30) List<@NotNull @Valid JobLanguageInput> languages) implements JobInput {}

    public record UpdateJobRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 10000) String description,
            @Size(max = 100) String city,
            @Pattern(regexp = "[A-Z]{2}") String country,
            WorkMode workMode,
            ContractType contractType,
            @DecimalMin("0") @DecimalMax("80") @Digits(integer = 2, fraction = 2)
            BigDecimal minimumExperienceYears,
            EducationLevel educationLevel,
            Instant applicationDeadline,
            @NotNull @Size(max = 100) List<@NotNull @Valid JobSkillInput> skills,
            @NotNull @Size(max = 30) List<@NotNull @Valid JobLanguageInput> languages,
            @NotNull @PositiveOrZero Long version) implements JobInput {}

    public record VersionRequest(@NotNull @PositiveOrZero Long version) {}
    public record CompanyCard(UUID id, String name, String logoUrl) {}
    public record Eligibility(boolean canApply, String reasonCode) {}

    public record JobCard(UUID id, String title, CompanyCard company, String city, String country,
            WorkMode workMode, ContractType contractType, BigDecimal minimumExperienceYears,
            JobStatus status, Instant applicationDeadline, Instant publishedAt,
            Eligibility eligibility, Boolean favorite) {}

    public record JobSkillView(UUID id, String name, boolean required, BigDecimal weight) {}
    public record JobLanguageView(UUID id, String name, LanguageLevel minimumLevel, boolean required) {}
    public record CurrentApplication(UUID id, String status) {}

    public sealed interface JobResponse permits JobDetail, ManagedJob {}

    public record JobDetail(UUID id, String title, CompanyCard company, String city, String country,
            WorkMode workMode, ContractType contractType, BigDecimal minimumExperienceYears,
            JobStatus status, Instant applicationDeadline, Instant publishedAt,
            Eligibility eligibility, Boolean favorite, String description,
            EducationLevel educationLevel, List<JobSkillView> skills,
            List<JobLanguageView> languages, CurrentApplication currentApplication) implements JobResponse {}

    public record ReadinessView(Readiness embedding, Readiness matching,
            String reasonCode, Instant updatedAt) {}

    public record ManagedJob(UUID id, String title, CompanyCard company, String city, String country,
            WorkMode workMode, ContractType contractType, BigDecimal minimumExperienceYears,
            JobStatus status, Instant applicationDeadline, Instant publishedAt,
            Eligibility eligibility, Boolean favorite, String description,
            EducationLevel educationLevel, List<JobSkillView> skills,
            List<JobLanguageView> languages, CurrentApplication currentApplication,
            long version, Instant createdAt, Instant updatedAt, UUID createdByUserId,
            ReadinessView readiness, int applicationCount,
            Set<JobAction> allowedActions) implements JobResponse {}

    public record PageResponse<T>(List<T> items, int page, int size,
            long totalElements, int totalPages) {}
}
