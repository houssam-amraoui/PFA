package com.recruitai.cv.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CvAnalysisResultParserTest {
    private final CvAnalysisResultParser parser = new CvAnalysisResultParser(
            new ObjectMapper().findAndRegisterModules());

    @Test
    void acceptsMissingOptionalValuesAndNormalizesCollections() {
        var result = parser.parse("""
                {"skills":[" Java ","Spring Boot"],"languages":[]}
                """);

        assertThat(result.suggestedJobTitle()).isNull();
        assertThat(result.experienceYears()).isNull();
        assertThat(result.skills()).containsExactly("Java", "Spring Boot");
        assertThat(result.education()).isEmpty();
        assertThat(result.experiences()).isEmpty();
        assertThat(result.certifications()).isEmpty();
    }

    @Test
    void acceptsACompleteValidResponse() {
        var result = parser.parse("""
                {
                  "suggestedJobTitle":"Backend Developer",
                  "professionalSummary":"Builds reliable services",
                  "experienceYears":2.50,
                  "skills":["Java"],
                  "education":[{"degree":"BSc","fieldOfStudy":null,"institution":"Example University",
                    "level":"BACHELOR","startDate":"2020-09","endDate":"2024-06"}],
                  "experiences":[{"jobTitle":"Developer","companyName":"Example Co","startDate":"2024-07",
                    "endDate":null,"current":true,"description":null}],
                  "certifications":[],
                  "languages":[{"name":"English","level":"FLUENT"}]
                }
                """);

        assertThat(result.experienceYears()).isEqualByComparingTo(new BigDecimal("2.50"));
        assertThat(result.education()).hasSize(1);
        assertThat(result.experiences()).hasSize(1);
    }

    @Test
    void rejectsMalformedUnknownAndInvalidRequiredDataSafely() {
        assertInvalid("not-json");
        assertInvalid("{\"skills\":[]} trailing commentary");
        assertInvalid("{\"skills\":[],\"skills\":[\"Java\"]}");
        assertInvalid("{\"skills\":[],\"unexpected\":true}");
        assertInvalid("{\"experiences\":[{\"jobTitle\":\"Engineer\",\"companyName\":null,"
                + "\"startDate\":\"2024-01\",\"endDate\":null,\"current\":true}]}");
        assertInvalid("{\"languages\":[{\"name\":\"English\",\"level\":\"UNKNOWN\"}]}");
    }

    private void assertInvalid(String value) {
        assertThatThrownBy(() -> parser.parse(value)).isInstanceOf(InvalidAiOutputException.class)
                .hasMessage("The AI response did not contain valid CV data")
                .satisfies(error -> assertThat(error.getMessage()).doesNotContain(value));
    }
}
