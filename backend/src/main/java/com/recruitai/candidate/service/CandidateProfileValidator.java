package com.recruitai.candidate.service;

import com.recruitai.candidate.api.CandidateAnalysisProfileAccess.*;
import com.recruitai.candidate.dto.CandidateDtos.*;
import com.recruitai.common.exception.ApiException;
import java.net.URI;
import java.util.*;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;

@Component
public class CandidateProfileValidator {
    public void validate(ProfessionalData professional) {
        List<CandidateRequestException.FieldProblem> errors = new ArrayList<>();
        duplicates(professional.skills(), SkillData::name, "professional.skills", "name", errors);
        duplicates(professional.languages(), LanguageData::name, "professional.languages", "name", errors);
        for (int index = 0; index < professional.experiences().size(); index++) {
            ExperienceData item = professional.experiences().get(index);
            if (item.current() && item.endDate() != null)
                error(errors, "professional.experiences[" + index + "].endDate", "MUTUALLY_EXCLUSIVE", "A current role cannot have an end date.");
            if (!item.current() && item.endDate() == null)
                error(errors, "professional.experiences[" + index + "].endDate", "REQUIRED", "A finished role requires an end date.");
            if (item.endDate() != null && item.endDate().isBefore(item.startDate()))
                error(errors, "professional.experiences[" + index + "].endDate", "INVALID_DATE_ORDER", "End date cannot precede start date.");
        }
        for (int index = 0; index < professional.education().size(); index++) {
            EducationData item = professional.education().get(index);
            if (item.startDate() != null && item.endDate() != null && item.endDate().isBefore(item.startDate()))
                error(errors, "professional.education[" + index + "].endDate", "INVALID_DATE_ORDER", "End date cannot precede start date.");
        }
        for (int index = 0; index < professional.certifications().size(); index++) {
            CertificationData item = professional.certifications().get(index);
            if (item.issueDate() != null && item.expirationDate() != null && item.expirationDate().isBefore(item.issueDate()))
                error(errors, "professional.certifications[" + index + "].expirationDate", "INVALID_DATE_ORDER", "Expiration cannot precede issue date.");
            if (hasText(item.credentialUrl()) && !httpUrl(item.credentialUrl()))
                error(errors, "professional.certifications[" + index + "].credentialUrl", "INVALID_FORMAT", "Use an HTTP or HTTPS URL without credentials.");
        }
        if (!errors.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Correct the invalid professional fields.");
    }

    public void validate(UpdateCandidateProfileRequest request) {
        List<CandidateRequestException.FieldProblem> errors = new ArrayList<>();
        if (hasText(request.city()) && !hasText(request.country()))
            error(errors, "country", "REQUIRED", "Country is required when city is provided.");
        duplicates(request.skills(), SkillInput::name, "skills", "name", errors);
        duplicates(request.languages(), LanguageInput::name, "languages", "name", errors);
        duplicates(request.preferredJobTitles(), Function.identity(), "preferredJobTitles", null, errors);
        duplicates(request.preferredLocations(), item -> item.country() + ":" + normalized(item.city()),
                "preferredLocations", "city", errors);
        for (int index = 0; index < request.experiences().size(); index++) {
            ExperienceInput item = request.experiences().get(index);
            if (item.current() && item.endDate() != null)
                error(errors, "experiences[" + index + "].endDate", "MUTUALLY_EXCLUSIVE", "A current role cannot have an end date.");
            if (!item.current() && item.endDate() == null)
                error(errors, "experiences[" + index + "].endDate", "REQUIRED", "A finished role requires an end date.");
            if (item.endDate() != null && item.endDate().isBefore(item.startDate()))
                error(errors, "experiences[" + index + "].endDate", "INVALID_DATE_ORDER", "End date cannot precede start date.");
        }
        for (int index = 0; index < request.education().size(); index++) {
            EducationInput item = request.education().get(index);
            if (item.startDate() != null && item.endDate() != null && item.endDate().isBefore(item.startDate()))
                error(errors, "education[" + index + "].endDate", "INVALID_DATE_ORDER", "End date cannot precede start date.");
        }
        for (int index = 0; index < request.certifications().size(); index++) {
            CertificationInput item = request.certifications().get(index);
            if (item.issueDate() != null && item.expirationDate() != null && item.expirationDate().isBefore(item.issueDate()))
                error(errors, "certifications[" + index + "].expirationDate", "INVALID_DATE_ORDER", "Expiration cannot precede issue date.");
            if (hasText(item.credentialUrl()) && !httpUrl(item.credentialUrl()))
                error(errors, "certifications[" + index + "].credentialUrl", "INVALID_FORMAT", "Use an HTTP or HTTPS URL without credentials.");
        }
        if (!errors.isEmpty()) throw new CandidateRequestException(errors);
    }

    private static <T> void duplicates(List<T> values, Function<T, String> key, String field,
            String child, List<CandidateRequestException.FieldProblem> errors) {
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < values.size(); index++) {
            if (!seen.add(normalized(key.apply(values.get(index))))) {
                error(errors, field + "[" + index + "]" + (child == null ? "" : "." + child),
                        "DUPLICATE", "Duplicate normalized value.");
            }
        }
    }
    static String normalized(String value) { return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT); }
    static String display(String value) { return value == null ? null : value.trim().replaceAll("\\s+", " "); }
    static String optional(String value) { String result = display(value); return result == null || result.isEmpty() ? null : result; }
    private static boolean hasText(String value) { return value != null && !value.isBlank(); }
    private static boolean httpUrl(String value) {
        try {
            URI uri = URI.create(value.trim());
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (IllegalArgumentException ignored) { return false; }
    }
    private static void error(List<CandidateRequestException.FieldProblem> errors, String field, String code, String message) {
        errors.add(new CandidateRequestException.FieldProblem(field, code, message));
    }
}
