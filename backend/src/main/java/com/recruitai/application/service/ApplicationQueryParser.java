package com.recruitai.application.service;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.common.exception.ApiException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

@Component
public class ApplicationQueryParser {
    private static final Set<String> LIST_KEYS = Set.of("status", "jobId", "q", "sort", "page", "size");
    private static final Set<String> HISTORY_KEYS = Set.of("sort", "page", "size");
    private static final Set<String> NOTE_KEYS = Set.of("sort", "page", "size");

    public CandidateApplicationQuery candidate(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, LIST_KEYS);
        SortValue sort = sort(single(parameters, "sort"), "submittedAt",
                Set.of("submittedAt", "updatedAt", "currentStatus"));
        return new CandidateApplicationQuery(statuses(parameters.get("status")),
                uuid(single(parameters, "jobId"), "jobId"), query(single(parameters, "q")),
                sort.field(), sort.direction(), integer(parameters, "page", 0, 0, Integer.MAX_VALUE),
                integer(parameters, "size", 20, 1, 100));
    }

    public RecruiterApplicationQuery recruiter(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, LIST_KEYS);
        SortValue sort = sort(single(parameters, "sort"), "submittedAt",
                Set.of("submittedAt", "updatedAt", "currentStatus"));
        return new RecruiterApplicationQuery(statuses(parameters.get("status")),
                uuid(single(parameters, "jobId"), "jobId"), query(single(parameters, "q")),
                sort.field(), sort.direction(), integer(parameters, "page", 0, 0, Integer.MAX_VALUE),
                integer(parameters, "size", 20, 1, 100));
    }

    public HistoryQuery history(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, HISTORY_KEYS);
        String rawSort = single(parameters, "sort");
        SortValue sort = rawSort == null
                ? new SortValue("changedAt", "asc")
                : sort(rawSort, "changedAt", Set.of("changedAt"));
        return new HistoryQuery(sort.direction(), integer(parameters, "page", 0, 0, Integer.MAX_VALUE),
                integer(parameters, "size", 20, 1, 100));
    }

    public NoteQuery notes(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters, NOTE_KEYS);
        SortValue sort = sort(single(parameters, "sort"), "createdAt", Set.of("createdAt", "updatedAt"));
        return new NoteQuery(sort.field(), sort.direction(),
                integer(parameters, "page", 0, 0, Integer.MAX_VALUE),
                integer(parameters, "size", 20, 1, 100));
    }

    private static Set<ApplicationStatus> statuses(List<String> values) {
        if (values == null) return Set.of();
        Set<ApplicationStatus> result = new LinkedHashSet<>();
        try {
            for (String value : values) result.add(ApplicationStatus.valueOf(value));
        } catch (IllegalArgumentException exception) {
            throw invalid("Unsupported application status.");
        }
        return Set.copyOf(result);
    }

    private static String query(String value) {
        String result = optional(value);
        if (result == null) return null;
        if (result.length() > 200) throw invalid("q must contain at most 200 characters.");
        return "%" + result.toLowerCase(java.util.Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    private static UUID uuid(String raw, String name) {
        if (raw == null) return null;
        try { return UUID.fromString(raw); }
        catch (IllegalArgumentException exception) { throw invalid("Invalid " + name + "."); }
    }

    private static int integer(MultiValueMap<String, String> parameters, String name,
            int defaultValue, int minimum, int maximum) {
        String raw = single(parameters, name);
        if (raw == null) return defaultValue;
        try {
            int result = Integer.parseInt(raw);
            if (result < minimum || result > maximum) throw invalid("Invalid " + name + ".");
            return result;
        } catch (NumberFormatException exception) { throw invalid("Invalid " + name + "."); }
    }

    private static SortValue sort(String raw, String defaultField, Set<String> fields) {
        if (raw == null) return new SortValue(defaultField, "desc");
        String[] parts = raw.split(",", -1);
        if (parts.length != 2 || !fields.contains(parts[0])
                || !("asc".equals(parts[1]) || "desc".equals(parts[1])))
            throw invalid("Unsupported sort. Use an allowed field with asc or desc.");
        return new SortValue(parts[0], parts[1]);
    }

    private static String single(MultiValueMap<String, String> parameters, String name) {
        List<String> values = parameters.get(name);
        if (values == null) return null;
        if (values.size() != 1) throw invalid("Query parameter must be supplied once: " + name);
        return values.getFirst();
    }

    private static String optional(String value) {
        if (value == null) return null;
        String result = value.trim();
        if (result.isEmpty()) throw invalid("Empty query parameters are not supported.");
        return result;
    }

    private static void rejectUnknown(MultiValueMap<String, String> parameters, Set<String> allowed) {
        parameters.keySet().stream().filter(key -> !allowed.contains(key)).findFirst()
                .ifPresent(key -> { throw invalid("Unsupported query parameter: " + key); });
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", detail);
    }

    public record HistoryQuery(String sortDirection, int page, int size) {}
    public record NoteQuery(String sortField, String sortDirection, int page, int size) {}
    private record SortValue(String field, String direction) {}
}
