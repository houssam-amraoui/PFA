package com.recruitai.cv.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.cv.dto.CvAnalysisResult;
import com.recruitai.cv.dto.CvAnalysisResult.*;
import java.math.BigDecimal;
import java.net.URI;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
final class CvAnalysisResultParser {
    private final ObjectMapper mapper;

    CvAnalysisResultParser(ObjectMapper mapper) {
        this.mapper = mapper.copy()
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
    }

    CvAnalysisResult parse(String json) {
        try {
            if (json == null || json.isBlank() || !mapper.readTree(json).isObject()) throw invalid();
            return validate(mapper.readValue(json, CvAnalysisResult.class));
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw invalid();
        }
    }

    String json(CvAnalysisResult result) {
        try { return mapper.writeValueAsString(result); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Validated analysis could not be serialized"); }
    }

    private static CvAnalysisResult validate(CvAnalysisResult value) {
        if (value == null) throw invalid();
        String title = optional(value.suggestedJobTitle(), 200);
        String summary = optional(value.professionalSummary(), 5000);
        BigDecimal years = value.experienceYears();
        if (years != null && (years.signum() < 0 || years.compareTo(new BigDecimal("80")) > 0
                || years.scale() > 2)) throw invalid();

        List<String> skills = strings(value.skills(), 100, 100);
        List<LanguageResult> languages = validateLanguages(list(value.languages()), 30);
        List<EducationResult> education = validateEducation(list(value.education()), 30);
        List<ExperienceResult> experiences = validateExperiences(list(value.experiences()), 50);
        List<CertificationResult> certifications = validateCertifications(list(value.certifications()), 50);
        return new CvAnalysisResult(title, summary, years, skills, education, experiences, certifications, languages);
    }

    private static List<EducationResult> validateEducation(List<EducationResult> values, int max) {
        size(values, max); List<EducationResult> result = new ArrayList<>(values.size());
        for (EducationResult item : values) {
            if (item == null) throw invalid();
            String degree = required(item.degree(), 200), institution = required(item.institution(), 200);
            dateOrder(item.startDate(), item.endDate());
            result.add(new EducationResult(degree, optional(item.fieldOfStudy(), 200), institution,
                    item.level(), item.startDate(), item.endDate()));
        }
        return List.copyOf(result);
    }

    private static List<ExperienceResult> validateExperiences(List<ExperienceResult> values, int max) {
        size(values, max); List<ExperienceResult> result = new ArrayList<>(values.size());
        for (ExperienceResult item : values) {
            if (item == null || item.startDate() == null || item.current() == null) throw invalid();
            if (item.current() == (item.endDate() != null)) throw invalid();
            dateOrder(item.startDate(), item.endDate());
            result.add(new ExperienceResult(required(item.jobTitle(), 200), required(item.companyName(), 200),
                    item.startDate(), item.endDate(), item.current(), optional(item.description(), 10000)));
        }
        return List.copyOf(result);
    }

    private static List<CertificationResult> validateCertifications(List<CertificationResult> values, int max) {
        size(values, max); List<CertificationResult> result = new ArrayList<>(values.size());
        for (CertificationResult item : values) {
            if (item == null) throw invalid();
            if (item.issueDate() != null && item.expirationDate() != null
                    && item.expirationDate().isBefore(item.issueDate())) throw invalid();
            String url = optional(item.credentialUrl(), 2048);
            if (url != null && !httpUrl(url)) throw invalid();
            result.add(new CertificationResult(required(item.name(), 200), optional(item.issuer(), 200),
                    item.issueDate(), item.expirationDate(), url));
        }
        return List.copyOf(result);
    }

    private static List<LanguageResult> validateLanguages(List<LanguageResult> values, int max) {
        size(values, max); List<LanguageResult> result = new ArrayList<>(values.size()); Set<String> seen = new HashSet<>();
        for (LanguageResult item : values) {
            if (item == null || item.level() == null) throw invalid();
            String name = required(item.name(), 100);
            if (!seen.add(normalized(name))) throw invalid();
            result.add(new LanguageResult(name, item.level()));
        }
        return List.copyOf(result);
    }

    private static List<String> strings(List<String> values, int maxItems, int maxLength) {
        values = list(values); size(values, maxItems); List<String> result = new ArrayList<>(values.size());
        Set<String> seen = new HashSet<>();
        for (String value : values) {
            String item = required(value, maxLength);
            if (!seen.add(normalized(item))) throw invalid();
            result.add(item);
        }
        return List.copyOf(result);
    }

    private static <T> List<T> list(List<T> values) { return values == null ? List.of() : values; }
    private static void size(List<?> values, int max) { if (values.size() > max) throw invalid(); }
    private static void dateOrder(YearMonth start, YearMonth end) {
        if (start != null && end != null && end.isBefore(start)) throw invalid();
    }
    private static String required(String value, int max) {
        String result = display(value); if (result == null || result.isEmpty() || result.length() > max) throw invalid();
        return result;
    }
    private static String optional(String value, int max) {
        String result = display(value); if (result == null || result.isEmpty()) return null;
        if (result.length() > max) throw invalid(); return result;
    }
    private static String display(String value) { return value == null ? null : value.trim().replaceAll("\\s+", " "); }
    private static String normalized(String value) { return value.toLowerCase(Locale.ROOT); }
    private static boolean httpUrl(String value) {
        try {
            URI uri = URI.create(value);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (IllegalArgumentException exception) { return false; }
    }
    private static InvalidAiOutputException invalid() { return new InvalidAiOutputException(); }
}
