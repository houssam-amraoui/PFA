package com.recruitai.admin.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.user.api.UserRole;
import com.recruitai.job.api.JobStatus;
import java.util.UUID;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

@Component
public class AdminQueryParser {
    private static final Set<String> USER_KEYS = Set.of("q", "role", "enabled", "sort", "page", "size");
    private static final Set<String> COMPANY_KEYS = Set.of(
            "q", "verificationStatus", "sort", "page", "size");
    private static final Set<String> JOB_KEYS = Set.of(
            "q", "status", "companyId", "verificationStatus", "sort", "page", "size");

    public UserQuery users(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, USER_KEYS);
        return new UserQuery(single(parameters, "q"), enums(parameters, "role", UserRole.class),
                bool(parameters, "enabled"), single(parameters, "sort"), page(parameters), size(parameters));
    }

    public CompanyQuery companies(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, COMPANY_KEYS);
        return new CompanyQuery(single(parameters, "q"),
                enums(parameters, "verificationStatus", VerificationStatus.class),
                single(parameters, "sort"), page(parameters), size(parameters));
    }

    public JobQuery jobs(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, JOB_KEYS);
        return new JobQuery(single(parameters, "q"), enums(parameters, "status", JobStatus.class),
                uuid(parameters, "companyId"),
                enums(parameters, "verificationStatus", VerificationStatus.class),
                single(parameters, "sort"), page(parameters), size(parameters));
    }

    public record UserQuery(String q, Set<UserRole> roles, Boolean enabled,
            String sort, int page, int size) {}
    public record CompanyQuery(String q, Set<VerificationStatus> statuses,
            String sort, int page, int size) {}
    public record JobQuery(String q, Set<JobStatus> statuses, UUID companyId,
            Set<VerificationStatus> verificationStatuses, String sort, int page, int size) {}

    private static void rejectUnknown(MultiValueMap<String, String> values, Set<String> allowed) {
        if (!allowed.containsAll(values.keySet())) throw invalid("Unsupported query parameter.");
    }

    private static String single(MultiValueMap<String, String> values, String name) {
        List<String> found = values.get(name);
        if (found == null) return null;
        if (found.size() != 1) throw invalid("Duplicate scalar query parameter.");
        return found.getFirst();
    }

    private static int page(MultiValueMap<String, String> values) {
        return integer(single(values, "page"), 0, 0, Integer.MAX_VALUE);
    }

    private static int size(MultiValueMap<String, String> values) {
        return integer(single(values, "size"), 20, 1, 100);
    }

    private static int integer(String raw, int fallback, int minimum, int maximum) {
        if (raw == null) return fallback;
        try {
            int value = Integer.parseInt(raw);
            if (value < minimum || value > maximum) throw invalid("Numeric query parameter is out of range.");
            return value;
        } catch (NumberFormatException exception) {
            throw invalid("Numeric query parameter is invalid.");
        }
    }

    private static Boolean bool(MultiValueMap<String, String> values, String name) {
        String raw = single(values, name);
        if (raw == null) return null;
        if (raw.equals("true")) return true;
        if (raw.equals("false")) return false;
        throw invalid("Boolean query parameter is invalid.");
    }

    private static UUID uuid(MultiValueMap<String, String> values, String name) {
        String raw = single(values, name);
        if (raw == null) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            throw invalid("UUID query parameter is invalid.");
        }
    }

    private static <E extends Enum<E>> Set<E> enums(MultiValueMap<String, String> values,
            String name, Class<E> type) {
        List<String> found = values.get(name);
        if (found == null) return Set.of();
        LinkedHashSet<E> result = new LinkedHashSet<>();
        try {
            for (String value : found) result.add(Enum.valueOf(type, value));
        } catch (IllegalArgumentException exception) {
            throw invalid("Enum query parameter is invalid.");
        }
        return Set.copyOf(result);
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", detail);
    }
}
