package com.recruitai.application.dto;

import com.recruitai.application.api.ApplicationStatus;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import com.recruitai.candidate.api.CandidateSkillSource;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.ProficiencyLevel;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ApplicationDtos {
    private ApplicationDtos() {}

    public record SubmitApplicationRequest(@NotNull UUID cvId, @Size(max = 5000) String coverLetter) {}
    public record UpdateStatusRequest(@NotNull ApplicationStatus status, @Size(max = 1000) String note,
                                      @NotNull @PositiveOrZero Long version) {}
    public record WithdrawApplicationRequest(@NotNull @PositiveOrZero Long version) {}
    public record CreateNoteRequest(@NotBlank @Size(max = 5000) String content) {}
    public record UpdateNoteRequest(@NotBlank @Size(max = 5000) String content,
                                    @NotNull @PositiveOrZero Long version) {}
    public record CompanyCard(UUID id, String name) {}
    public record JobCard(UUID id, String title, CompanyCard company) {}
    public record ApplicationCard(UUID id, long version, JobCard job,
            ApplicationStatus currentStatus, Instant submittedAt, Instant updatedAt) {}
    public record SubmittedCv(UUID id, String originalFilename, String mimeType, long sizeBytes) {}
    public record CandidateApplication(UUID id, long version, JobCard job,
            ApplicationStatus currentStatus, Instant submittedAt, Instant updatedAt,
            String coverLetter, SubmittedCv cv, boolean canWithdraw) {}
    public record CandidateCard(UUID id, String displayName) {}
    public record RecruiterApplicationCard(UUID id, long version, JobCard job,
            ApplicationStatus currentStatus, Instant submittedAt, Instant updatedAt,
            CandidateCard candidate) {}
    public record ProfessionalSkill(UUID id, String name, ProficiencyLevel proficiencyLevel,
            BigDecimal yearsOfExperience, CandidateSkillSource source) {}
    public record ProfessionalLanguage(UUID id, String name, LanguageLevel level) {}
    public record ProfessionalExperience(UUID id, String jobTitle, String companyName,
            YearMonth startDate, YearMonth endDate, boolean current, String description) {}
    public record ProfessionalEducation(UUID id, String degree, String fieldOfStudy,
            String institution, EducationLevel level, YearMonth startDate, YearMonth endDate) {}
    public record ProfessionalCertification(UUID id, String name, String issuer,
            LocalDate issueDate, LocalDate expirationDate, String credentialUrl) {}
    public record ProfessionalView(String headline, String summary, BigDecimal totalExperienceYears,
            EducationLevel educationLevel, List<ProfessionalSkill> skills,
            List<ProfessionalExperience> experiences, List<ProfessionalEducation> education,
            List<ProfessionalCertification> certifications, List<ProfessionalLanguage> languages) {}
    public record ProfessionalDiscovery(UUID id, String displayName, String city,
            String country, ProfessionalView professional) {}
    public record RecruiterApplication(UUID id, long version, JobCard job,
            ApplicationStatus currentStatus, Instant submittedAt, Instant updatedAt,
            CandidateCard candidate, String coverLetter, SubmittedCv cv,
            ProfessionalDiscovery candidateProfile, List<ApplicationStatus> allowedStatusTransitions,
            boolean canScheduleInterview) {}
    public record Actor(String displayName, String role) {}
    public record HistoryEntry(UUID id, ApplicationStatus fromStatus, ApplicationStatus toStatus,
            Actor actor, String note, Instant changedAt) {}
    public record NoteAuthor(UUID id, String displayName) {}
    public record NoteView(UUID id, long version, NoteAuthor author, String content,
            Instant createdAt, Instant updatedAt, boolean canEdit) {}
    public record PageResponse<T>(List<T> items, int page, int size,
                                  long totalElements, int totalPages) {}
}
