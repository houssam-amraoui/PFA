package com.recruitai.interview.dto;

import com.recruitai.interview.api.CandidateResponse;
import com.recruitai.interview.api.InterviewMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class InterviewDtos {
    private InterviewDtos() {}

    public record CreateInterviewRequest(@NotNull OffsetDateTime scheduledAt,
            @NotBlank @Size(max = 100) String timeZone, @NotNull InterviewMode mode,
            @NotBlank @Size(max = 2048) String locationOrUrl,
            @Size(max = 5000) String instructions,
            @NotNull @PositiveOrZero Long applicationVersion) {}

    public record UpdateInterviewRequest(@NotNull OffsetDateTime scheduledAt,
            @NotBlank @Size(max = 100) String timeZone, @NotNull InterviewMode mode,
            @NotBlank @Size(max = 2048) String locationOrUrl,
            @Size(max = 5000) String instructions,
            @NotNull @PositiveOrZero Long version) {}

    public record RespondRequest(@NotNull CandidateResponse response,
            @NotNull @PositiveOrZero Long version) {}
    public record JobCard(UUID id, String title) {}
    public record CompanyCard(UUID id, String name) {}
    public record CandidateCard(UUID id, String displayName) {}
    public record InterviewView(UUID id, long version, UUID applicationId,
            Instant scheduledAt, String timeZone, InterviewMode mode, String locationOrUrl,
            String instructions, JobCard job, CompanyCard company, CandidateCard candidate,
            CandidateResponse candidateResponse, Instant createdAt, Instant updatedAt,
            boolean canRespond, boolean canEdit) {}
    public record PageResponse<T>(List<T> items, int page, int size,
                                  long totalElements, int totalPages) {}
}
