package com.recruitai.matching.service;

import com.recruitai.candidate.api.WorkMode;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class LocationWorkModeComponentScorer {
    public ComponentScore score(WorkMode jobMode, String jobCity, String jobCountry,
            Set<WorkMode> acceptedModes, Collection<LocationPreference> preferredLocations) {
        Objects.requireNonNull(acceptedModes, "acceptedModes");
        Objects.requireNonNull(preferredLocations, "preferredLocations");
        boolean hasLocation = hasText(jobCity) || hasText(jobCountry);
        if (jobMode == null && !hasLocation)
            return ComponentScore.inapplicable("The job has no location or work-mode requirement.");

        boolean modeAccepted = jobMode == null || acceptedModes.isEmpty() || acceptedModes.contains(jobMode);
        if (!modeAccepted)
            return ComponentScore.applicable(BigDecimal.ZERO, "The candidate does not accept the job's " + jobMode + " work mode.");
        if (jobMode == WorkMode.REMOTE)
            return ComponentScore.applicable(BigDecimal.valueOf(100),
                    "The candidate accepts remote work, so a city mismatch does not reduce this component.");

        boolean locationAccepted = !hasLocation || preferredLocations.isEmpty()
                || preferredLocations.stream().anyMatch(location -> location.matches(jobCity, jobCountry));
        return ComponentScore.applicable(locationAccepted ? BigDecimal.valueOf(100) : BigDecimal.ZERO,
                locationAccepted
                        ? "The accepted work mode and location preference are compatible with the job."
                        : "The work mode is accepted, but the job location is outside the candidate's preferences.");
    }

    private static boolean hasText(String value) { return value != null && !value.isBlank(); }
    private static String normalized(String value) {
        return value == null ? null : value.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public record LocationPreference(String country, String city) {
        public LocationPreference {
            Objects.requireNonNull(country, "country");
            if (country.isBlank()) throw new IllegalArgumentException("country cannot be blank");
        }

        boolean matches(String jobCity, String jobCountry) {
            if (!country.equalsIgnoreCase(jobCountry)) return false;
            return !hasText(city) || Objects.equals(normalized(city), normalized(jobCity));
        }
    }
}
