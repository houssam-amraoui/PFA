package com.recruitai.job.service;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.common.exception.ApiException;
import com.recruitai.job.api.JobStatus;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

@Component
public class JobQueryParser {
    private static final Set<String> PUBLIC_KEYS = Set.of("q", "workMode", "contractType",
            "skill", "city", "country", "companyId", "minExperience", "maxExperience",
            "educationLevel", "sort", "page", "size");
    private static final Set<String> COMPANY_KEYS = Set.of("q", "status", "workMode",
            "contractType", "sort", "page", "size");

    public PublicJobQuery publicQuery(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, PUBLIC_KEYS);
        String q = query(single(parameters, "q"));
        BigDecimal minimum = decimal(single(parameters, "minExperience"), "minExperience");
        BigDecimal maximum = decimal(single(parameters, "maxExperience"), "maxExperience");
        if (minimum != null && maximum != null && minimum.compareTo(maximum) > 0)
            throw invalid("minExperience cannot exceed maxExperience.");
        checkExperience(minimum, "minExperience");
        checkExperience(maximum, "maxExperience");
        SortValue sort = sort(single(parameters, "sort"), "publishedAt",
                Set.of("publishedAt", "title", "applicationDeadline"));
        String country = optional(single(parameters, "country"));
        if (country != null && !country.matches("[A-Za-z]{2}"))
            throw invalid("country must be a two-letter code.");
        return new PublicJobQuery(q, enums(parameters.get("workMode"), WorkMode::valueOf),
                enums(parameters.get("contractType"), ContractType::valueOf),
                normalized(parameters.get("skill")), lower(single(parameters, "city")),
                lower(country), uuid(single(parameters, "companyId"), "companyId"), minimum,
                maximum, enums(parameters.get("educationLevel"), EducationLevel::valueOf),
                sort.field(), sort.direction(), integer(parameters, "page", 0, 0, Integer.MAX_VALUE),
                integer(parameters, "size", 20, 1, 100));
    }

    public CompanyJobQuery companyQuery(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, COMPANY_KEYS);
        SortValue sort = sort(single(parameters, "sort"), "createdAt",
                Set.of("createdAt", "title", "applicationDeadline", "status"));
        return new CompanyJobQuery(query(single(parameters, "q")),
                enums(parameters.get("status"), JobStatus::valueOf),
                enums(parameters.get("workMode"), WorkMode::valueOf),
                enums(parameters.get("contractType"), ContractType::valueOf),
                sort.field(), sort.direction(), integer(parameters, "page", 0, 0, Integer.MAX_VALUE),
                integer(parameters, "size", 20, 1, 100));
    }

    private static void rejectUnknown(MultiValueMap<String, String> parameters, Set<String> allowed) {
        parameters.keySet().stream().filter(key -> !allowed.contains(key)).findFirst()
                .ifPresent(key -> { throw invalid("Unsupported query parameter: " + key); });
    }

    private static String single(MultiValueMap<String, String> parameters, String name) {
        List<String> values = parameters.get(name);
        if (values == null) return null;
        if (values.size() != 1) throw invalid("Query parameter must be supplied once: " + name);
        return values.getFirst();
    }

    private static int integer(MultiValueMap<String, String> parameters, String name,
            int defaultValue, int minimum, int maximum) {
        String raw = single(parameters, name);
        if (raw == null) return defaultValue;
        try {
            int result = Integer.parseInt(raw);
            if (result < minimum || result > maximum) throw invalid("Invalid " + name + ".");
            return result;
        } catch (NumberFormatException exception) {
            throw invalid("Invalid " + name + ".");
        }
    }

    private static BigDecimal decimal(String raw, String name) {
        if (raw == null) return null;
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException exception) {
            throw invalid("Invalid " + name + ".");
        }
    }

    private static void checkExperience(BigDecimal value, String name) {
        if (value != null && (value.signum() < 0 || value.compareTo(BigDecimal.valueOf(80)) > 0))
            throw invalid(name + " must be between 0 and 80.");
    }

    private static UUID uuid(String raw, String name) {
        if (raw == null) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            throw invalid("Invalid " + name + ".");
        }
    }

    private static <E> Set<E> enums(List<String> values, Function<String, E> parser) {
        if (values == null) return Set.of();
        Set<E> result = new LinkedHashSet<>();
        try {
            for (String value : values) result.add(parser.apply(value));
        } catch (IllegalArgumentException exception) {
            throw invalid("Unsupported enum filter value.");
        }
        return Set.copyOf(result);
    }

    private static Set<String> normalized(List<String> values) {
        if (values == null) return Set.of();
        Set<String> result = new LinkedHashSet<>();
        for (String value : values) {
            String normalized = JobInputValidator.normalized(value);
            if (normalized.isEmpty() || normalized.length() > 100)
                throw invalid("Invalid skill filter.");
            result.add(normalized);
        }
        return Set.copyOf(result);
    }

    private static String query(String value) {
        String result = optional(value);
        if (result == null) return null;
        if (result.length() > 200) throw invalid("q must contain at most 200 characters.");
        return "%" + escapeLike(result.toLowerCase(java.util.Locale.ROOT)) + "%";
    }

    private static String lower(String value) {
        String result = optional(value);
        return result == null ? null : result.toLowerCase(java.util.Locale.ROOT);
    }

    private static String optional(String value) {
        if (value == null) return null;
        String result = value.trim();
        if (result.isEmpty()) throw invalid("Empty query parameters are not supported.");
        return result;
    }

    private static SortValue sort(String raw, String defaultField, Set<String> fields) {
        if (raw == null) return new SortValue(defaultField, "desc");
        String[] parts = raw.split(",", -1);
        if (parts.length != 2 || !fields.contains(parts[0])
                || !("asc".equals(parts[1]) || "desc".equals(parts[1])))
            throw invalid("Unsupported sort. Use an allowed field with asc or desc.");
        return new SortValue(parts[0], parts[1]);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", detail);
    }

    private record SortValue(String field, String direction) {}
}
