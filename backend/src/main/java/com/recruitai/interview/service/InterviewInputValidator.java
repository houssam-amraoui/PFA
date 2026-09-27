package com.recruitai.interview.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.interview.api.InterviewMode;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.zone.ZoneRulesException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class InterviewInputValidator {
    public InterviewCommand validate(OffsetDateTime scheduledAt, String timeZone, InterviewMode mode,
            String locationOrUrl, String instructions, Instant now) {
        if (scheduledAt == null || timeZone == null || mode == null || locationOrUrl == null)
            throw invalid("Interview schedule fields are required.");
        Instant instant = scheduledAt.toInstant();
        if (!instant.isAfter(now)) throw invalid("Interview time must be in the future.");
        String zoneName = timeZone.trim();
        ZoneId zone;
        try {
            if (!ZoneId.getAvailableZoneIds().contains(zoneName)) throw new ZoneRulesException(zoneName);
            zone = ZoneId.of(zoneName);
        } catch (ZoneRulesException exception) {
            throw invalid("The time zone must be a valid IANA identifier.");
        }
        if (!zone.getRules().getOffset(instant).equals(scheduledAt.getOffset()))
            throw invalid("The supplied offset does not match the time zone at the interview time.");

        String logistics = locationOrUrl.trim();
        if (logistics.isEmpty()) throw invalid("Interview location or connection details are required.");
        if (mode == InterviewMode.VIDEO) validateUrl(logistics);
        else if (logistics.length() > 500)
            throw invalid("Onsite and phone details must contain at most 500 characters.");
        String normalizedInstructions = optional(instructions);
        return new InterviewCommand(instant, zoneName, mode, logistics, normalizedInstructions);
    }

    private static void validateUrl(String value) {
        try {
            URI uri = new URI(value);
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null)
                throw invalid("Video interviews require a safe HTTP(S) meeting URL.");
        } catch (URISyntaxException exception) {
            throw invalid("Video interviews require a safe HTTP(S) meeting URL.");
        }
    }

    private static String optional(String value) {
        if (value == null) return null;
        String result = value.trim();
        return result.isEmpty() ? null : result;
    }

    private static ApiException invalid(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", detail);
    }

    public record InterviewCommand(Instant scheduledAt, String timeZone, InterviewMode mode,
                                   String locationOrUrl, String instructions) {}
}
