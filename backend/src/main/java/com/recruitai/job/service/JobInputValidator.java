package com.recruitai.job.service;

import com.recruitai.candidate.api.WorkMode;
import com.recruitai.job.dto.JobDtos.JobInput;
import com.recruitai.job.dto.JobDtos.JobLanguageInput;
import com.recruitai.job.dto.JobDtos.JobSkillInput;
import com.recruitai.job.entity.Job;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class JobInputValidator {
    private final Clock clock;

    public JobInputValidator(Clock clock) {
        this.clock = clock;
    }

    public void validate(JobInput input, boolean publicationRequired) {
        List<JobRequestException.FieldProblem> errors = new ArrayList<>();
        if (hasText(input.city()) && !hasText(input.country()))
            error(errors, "country", "REQUIRED", "Country is required when city is provided.");
        if (input.applicationDeadline() != null && !input.applicationDeadline().isAfter(clock.instant()))
            error(errors, "applicationDeadline", "INVALID_DATE_ORDER", "Application deadline must be in the future.");
        duplicatesSkills(input.skills(), errors);
        duplicatesLanguages(input.languages(), errors);
        validateWeights(input.skills(), errors);
        if (publicationRequired) publication(input, errors);
        if (!errors.isEmpty()) throw new JobRequestException(errors);
    }

    public void validateForPublication(Job job) {
        List<JobRequestException.FieldProblem> errors = new ArrayList<>();
        if (!hasText(job.description()))
            error(errors, "description", "REQUIRED", "Description is required for publication.");
        if (job.workMode() == null)
            error(errors, "workMode", "REQUIRED", "Work mode is required for publication.");
        if (job.contractType() == null)
            error(errors, "contractType", "REQUIRED", "Contract type is required for publication.");
        if (job.applicationDeadline() == null)
            error(errors, "applicationDeadline", "REQUIRED", "Application deadline is required for publication.");
        else if (!job.applicationDeadline().isAfter(clock.instant()))
            error(errors, "applicationDeadline", "INVALID_DATE_ORDER", "Application deadline must be in the future.");
        if ((job.workMode() == WorkMode.ONSITE || job.workMode() == WorkMode.HYBRID)
                && (!hasText(job.city()) || !hasText(job.country()))) {
            error(errors, "city", "REQUIRED", "City and country are required for onsite or hybrid work.");
        }
        if (!errors.isEmpty()) throw new JobRequestException(errors);
    }

    private static void publication(JobInput input, List<JobRequestException.FieldProblem> errors) {
        if (!hasText(input.description()))
            error(errors, "description", "REQUIRED", "Description is required for a published job.");
        if (input.workMode() == null)
            error(errors, "workMode", "REQUIRED", "Work mode is required for a published job.");
        if (input.contractType() == null)
            error(errors, "contractType", "REQUIRED", "Contract type is required for a published job.");
        if (input.applicationDeadline() == null)
            error(errors, "applicationDeadline", "REQUIRED", "Application deadline is required for a published job.");
        if ((input.workMode() == WorkMode.ONSITE || input.workMode() == WorkMode.HYBRID)
                && (!hasText(input.city()) || !hasText(input.country())))
            error(errors, "city", "REQUIRED", "City and country are required for onsite or hybrid work.");
    }

    private static void duplicatesSkills(List<JobSkillInput> values,
            List<JobRequestException.FieldProblem> errors) {
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < values.size(); index++) {
            if (!seen.add(normalized(values.get(index).name())))
                error(errors, "skills[" + index + "].name", "DUPLICATE", "Duplicate normalized skill.");
        }
    }

    private static void duplicatesLanguages(List<JobLanguageInput> values,
            List<JobRequestException.FieldProblem> errors) {
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < values.size(); index++) {
            if (!seen.add(normalized(values.get(index).name())))
                error(errors, "languages[" + index + "].name", "DUPLICATE", "Duplicate normalized language.");
        }
    }

    private static void validateWeights(List<JobSkillInput> values,
            List<JobRequestException.FieldProblem> errors) {
        BigDecimal minimumRequiredEffective = values.stream().filter(JobSkillInput::required)
                .map(JobSkillInput::weight).filter(JobInputValidator::validWeight)
                .map(weight -> weight.multiply(BigDecimal.TWO)).min(BigDecimal::compareTo).orElse(null);
        BigDecimal maximumOptional = values.stream().filter(value -> !value.required())
                .map(JobSkillInput::weight).filter(JobInputValidator::validWeight)
                .max(BigDecimal::compareTo).orElse(null);
        if (minimumRequiredEffective != null && maximumOptional != null
                && minimumRequiredEffective.compareTo(maximumOptional) <= 0) {
            error(errors, "skills", "OUT_OF_RANGE",
                    "Every required effective weight must exceed every optional weight.");
        }
    }

    private static boolean validWeight(BigDecimal value) {
        return value != null && value.signum() > 0 && value.compareTo(BigDecimal.valueOf(100)) <= 0;
    }

    static String normalized(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    static String display(String value) {
        return value == null ? null : value.trim().replaceAll("\\s+", " ");
    }

    static String optional(String value) {
        String result = display(value);
        return result == null || result.isEmpty() ? null : result;
    }

    private static boolean hasText(String value) { return value != null && !value.isBlank(); }

    private static void error(List<JobRequestException.FieldProblem> errors,
            String field, String code, String message) {
        errors.add(new JobRequestException.FieldProblem(field, code, message));
    }
}
