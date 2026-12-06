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

    @Test
    void preservesUsableProviderFactsWithUnknownQualificationsAndMissingRequiredFacts() {
        var result = parser.parseProvider("""
                {
                  "suggestedJobTitle":"Android and Web Developer",
                  "experienceYears":3,"skills":["Java","Kotlin"],
                  "education":[
                    {"degree":"Certificate","institution":"Training provider","level":"CERTIFIED",
                     "startDate":"2017-01","endDate":"2020-01"},
                    {"degree":"Technical diploma","institution":"Technical institute","level":"TECHNICAL_DEGREE"},
                    {"degree":"Secondary diploma","institution":null,"level":"SECONDARY"}],
                  "experiences":[
                    {"jobTitle":"Intern","companyName":"Institute","startDate":"2020-05",
                     "endDate":"2020-06","current":false},
                    {"jobTitle":"Freelancer","companyName":null,"startDate":"2018-01",
                     "endDate":"2020-01","current":false}],
                  "certifications":[{"name":"Certificate","issuer":"Training provider","issueDate":"2017-01-01"}],
                  "languages":[{"name":"French","level":"ADVANCED"}]
                }
                """);

        assertThat(result.suggestedJobTitle()).isEqualTo("Android and Web Developer");
        assertThat(result.skills()).containsExactly("Java", "Kotlin");
        assertThat(result.education()).hasSize(2).allSatisfy(item -> assertThat(item.level()).isNull());
        assertThat(result.education().getFirst().institution()).isEqualTo("Training provider");
        assertThat(result.experiences()).singleElement().satisfies(item -> {
            assertThat(item.jobTitle()).isEqualTo("Intern");
            assertThat(item.companyName()).isEqualTo("Institute");
        });
        assertThat(result.certifications()).hasSize(1);
        assertThat(result.languages()).hasSize(1);
        assertThat(parser.parse(parser.json(result))).isEqualTo(result);
    }

    @Test
    void providerNormalizationStillRejectsMalformedUnsafeAndOutOfRangeData() {
        for (String json : java.util.List.of(
                "{\"education\":[]} trailing", "{\"education\":[],\"education\":[]}",
                "{\"education\":{}}", "{\"education\":[null]}",
                "{\"education\":[{\"degree\":\"Diploma\",\"institution\":\"Institute\",\"level\":123}]}",
                "{\"unexpected\":true}", "{\"experienceYears\":81}",
                "{\"languages\":[{\"name\":\"French\",\"level\":\"UNKNOWN\"}]}",
                "{\"experiences\":[{\"jobTitle\":\"Dev\",\"companyName\":\"Co\",\"startDate\":\"2020-01\",\"current\":false}]}")) {
            assertThatThrownBy(() -> parser.parseProvider(json)).isInstanceOf(InvalidAiOutputException.class);
        }
    }
}
