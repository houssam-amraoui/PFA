package com.recruitai.cv.service;

import com.recruitai.common.exception.ApiException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;

@Component
public class CvQueryParser {
    private static final Set<String> KEYS = Set.of("analysisStatus", "primary", "sort", "page", "size");
    private static final Set<String> STATUSES = Set.of("PENDING", "PROCESSING", "COMPLETED", "FAILED");

    public CvListQuery parse(MultiValueMap<String, String> parameters) {
        parameters.keySet().stream().filter(key -> !KEYS.contains(key)).findFirst()
                .ifPresent(key -> { throw invalid("Unsupported query parameter: " + key); });
        Set<String> statuses = new LinkedHashSet<>();
        if (parameters.containsKey("analysisStatus")) {
            for (String value : parameters.get("analysisStatus")) {
                if (!STATUSES.contains(value)) throw invalid("Unsupported analysisStatus value.");
                statuses.add(value);
            }
        }
        String sortValue = single(parameters, "sort");
        String field = "uploadedAt";
        String direction = "desc";
        if (sortValue != null) {
            String[] parts = sortValue.split(",", -1);
            if (parts.length != 2 || !(parts[0].equals("uploadedAt") || parts[0].equals("originalFilename"))
                    || !(parts[1].equals("asc") || parts[1].equals("desc")))
                throw invalid("Unsupported sort. Use uploadedAt or originalFilename with asc or desc.");
            field = parts[0]; direction = parts[1];
        }
        String primaryValue = single(parameters, "primary");
        Boolean primary = primaryValue == null ? null : switch (primaryValue) {
            case "true" -> true; case "false" -> false; default -> throw invalid("primary must be true or false.");
        };
        return new CvListQuery(Set.copyOf(statuses), primary, field, direction,
                integer(parameters, "page", 0, 0, Integer.MAX_VALUE),
                integer(parameters, "size", 20, 1, 100));
    }

    private static String single(MultiValueMap<String, String> parameters, String name) {
        List<String> values = parameters.get(name);
        if (values == null) return null;
        if (values.size() != 1 || values.getFirst().isBlank()) throw invalid("Invalid " + name + " parameter.");
        return values.getFirst();
    }

    private static int integer(MultiValueMap<String, String> parameters, String name,
            int fallback, int minimum, int maximum) {
        String raw = single(parameters, name);
        if (raw == null) return fallback;
        try {
            int value = Integer.parseInt(raw);
            if (value < minimum || value > maximum) throw invalid("Invalid " + name + ".");
            return value;
        } catch (NumberFormatException exception) { throw invalid("Invalid " + name + "."); }
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", detail);
    }
}
