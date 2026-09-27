package com.recruitai.job;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.job.dto.JobDtos.CreateJobRequest;
import com.recruitai.job.dto.JobDtos.JobLanguageInput;
import com.recruitai.job.dto.JobDtos.JobSkillInput;
import com.recruitai.job.service.JobInputValidator;
import com.recruitai.job.service.JobRequestException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobInputValidatorTest {
    private static final Instant NOW = Instant.parse("2026-09-24T12:00:00Z");
    private final JobInputValidator validator = new JobInputValidator(
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void draftAllowsPublicationFieldsToBeAbsentButRejectsPastDeadlines() {
        validator.validate(draft(null, List.of()), false);

        assertThatThrownBy(() -> validator.validate(draft(NOW, List.of()), false))
                .isInstanceOf(JobRequestException.class)
                .satisfies(error -> assertThat(((JobRequestException) error).fieldProblems())
                        .extracting(JobRequestException.FieldProblem::field)
                        .contains("applicationDeadline"));
    }

    @Test
    void rejectsDuplicateRequirementsAndInvalidEffectiveWeightOrdering() {
        var skills = List.of(
                new JobSkillInput("Java", true, new BigDecimal("1.00")),
                new JobSkillInput(" java ", false, new BigDecimal("3.00")));

        assertThatThrownBy(() -> validator.validate(draft(NOW.plusSeconds(3600), skills), false))
                .isInstanceOf(JobRequestException.class)
                .satisfies(error -> assertThat(((JobRequestException) error).fieldProblems())
                        .extracting(JobRequestException.FieldProblem::code)
                        .contains("DUPLICATE", "OUT_OF_RANGE"));
    }

    @Test
    void publishedInputRequiresDescriptionModeContractDeadlineAndLocation() {
        assertThatThrownBy(() -> validator.validate(draft(null, List.of()), true))
                .isInstanceOf(JobRequestException.class)
                .satisfies(error -> assertThat(((JobRequestException) error).fieldProblems())
                        .extracting(JobRequestException.FieldProblem::field)
                        .contains("description", "workMode", "contractType", "applicationDeadline"));
    }

    private static CreateJobRequest draft(Instant deadline, List<JobSkillInput> skills) {
        return new CreateJobRequest("Backend Engineer", null, null, null,
                null, null, null, null, deadline, skills, List.<JobLanguageInput>of());
    }
}
