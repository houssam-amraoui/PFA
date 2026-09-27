package com.recruitai.interview.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.interview.api.CandidateResponse;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

@Component
public class InterviewQueryParser {
    private static final Set<String> KEYS = Set.of(
            "applicationId", "jobId", "response", "from", "to", "sort", "page", "size");

    public InterviewQuery parse(MultiValueMap<String, String> parameters) {
        rejectUnknown(parameters);
        Instant from = instant(single(parameters, "from"), "from");
        Instant to = instant(single(parameters, "to"), "to");
        if (from != null && to != null && !from.isBefore(to))
            throw invalid("from must be earlier than to.");
        SortValue sort = sort(single(parameters, "sort"));
        return new InterviewQuery(uuid(single(parameters, "applicationId"), "applicationId"),
                uuid(single(parameters, "jobId"), "jobId"), responses(parameters.get("response")),
                from, to, sort.field(), sort.direction(),
                integer(parameters, "page", 0, 0, Integer.MAX_VALUE),
                integer(parameters, "size", 20, 1, 100));
    }

    private static Set<CandidateResponse> responses(List<String> values) {
        if (values == null) return Set.of();
        Set<CandidateResponse> result = new LinkedHashSet<>();
        try {
            for (String value : values) result.add(CandidateResponse.valueOf(value));
        } catch (IllegalArgumentException exception) {
            throw invalid("Unsupported candidate response.");
        }
        return Set.copyOf(result);
    }

    private static SortValue sort(String raw) {
        if (raw == null) return new SortValue("scheduledAt", "asc");
        String[] parts = raw.split(",", -1);
        if (parts.length != 2 || !("scheduledAt".equals(parts[0]) || "createdAt".equals(parts[0]))
                || !("asc".equals(parts[1]) || "desc".equals(parts[1])))
            throw invalid("Unsupported sort. Use scheduledAt or createdAt with asc or desc.");
        return new SortValue(parts[0], parts[1]);
    }

    private static Instant instant(String raw, String name) {
        if (raw == null) return null;
        try { return Instant.parse(raw); }
        catch (DateTimeParseException exception) { throw invalid("Invalid " + name + " instant."); }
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

    private static String single(MultiValueMap<String, String> parameters, String name) {
        List<String> values = parameters.get(name);
        if (values == null) return null;
        if (values.size() != 1) throw invalid("Query parameter must be supplied once: " + name);
        String value = values.getFirst().trim();
        if (value.isEmpty()) throw invalid("Empty query parameters are not supported.");
        return value;
    }

    private static void rejectUnknown(MultiValueMap<String, String> parameters) {
        parameters.keySet().stream().filter(key -> !KEYS.contains(key)).findFirst()
                .ifPresent(key -> { throw invalid("Unsupported query parameter: " + key); });
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", detail);
    }

    private record SortValue(String field, String direction) {}
}
