package com.recruitai.company.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.dto.CompanyDtos.CreateCompanyRequest;
import com.recruitai.company.dto.CompanyDtos.UpdateCompanyRequest;
import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class CompanyInputValidator {
    public void validate(CreateCompanyRequest request) {
        validate(request.name(), request.description(), request.industry(), request.website(),
                request.city(), request.country());
    }

    public void validate(UpdateCompanyRequest request) {
        validate(request.name(), request.description(), request.industry(), request.website(),
                request.city(), request.country());
    }

    private static void validate(String name, String description, String industry,
            String website, String city, String country) {
        if (name == null || name.isBlank() || name.length() > 200) invalid("Company name is invalid.");
        if (description != null && description.length() > 10000) invalid("Company description is too long.");
        if (industry != null && industry.length() > 200) invalid("Industry is too long.");
        if (website != null && website.length() > 2048) invalid("Website is too long.");
        if (city != null && city.length() > 100) invalid("City is too long.");
        if (country != null && !country.matches("[A-Z]{2}")) invalid("Country must use a two-letter code.");
        if (optional(city) != null && optional(country) == null) {
            invalid("A country is required when a city is provided.");
        }
        String normalizedWebsite = optional(website);
        if (normalizedWebsite == null) return;
        try {
            URI uri = new URI(normalizedWebsite);
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null) {
                invalid("Website must be an HTTP(S) URL without embedded credentials.");
            }
        } catch (URISyntaxException exception) {
            invalid("Website must be a valid HTTP(S) URL.");
        }
    }

    static String required(String value) { return value.trim(); }
    static String optional(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static void invalid(String message) {
        throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }
}
