package com.recruitai.cv.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.ai.api.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CvAnalysisInterpreterTest {
    private final AiChatProvider provider = mock(AiChatProvider.class);
    private final AiProviderIdentity identity = new AiProviderIdentity("lm-studio", "local-model");
    private final CvAnalysisInterpreter interpreter = new CvAnalysisInterpreter(provider,
            new CvAnalysisResultParser(new ObjectMapper().findAndRegisterModules()));

    @Test
    void acceptsValidOutputWithoutRetry() {
        when(provider.complete(any())).thenReturn(response("{\"skills\":[\"Java\"]}"));

        assertThat(interpreter.analyze("CV facts").result().skills()).containsExactly("Java");
        verify(provider).complete(any());
    }

    @Test
    void acceptsUnsupportedEducationLabelsAndMissingFactsWithSpringJsonConfiguration() {
        var springMapper = Jackson2ObjectMapperBuilder.json()
                .featuresToEnable(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
        var configuredInterpreter = new CvAnalysisInterpreter(provider, new CvAnalysisResultParser(springMapper));
        when(provider.complete(any())).thenReturn(response("""
                {
                  "suggestedJobTitle":"Android Developer",
                  "professionalSummary":"Developer summary",
                  "experienceYears":3,
                  "skills":["Java","Kotlin","C#","JavaScript","PHP","HTML5","CSS3",
                    "SQL Server","MySQL","RxJava","Dagger","RoomDB","Retrofit","Glide",
                    "jQuery","Crystal Report","Firebase","Git","GitHub","Visual Studio",
                    "Android Studio","NetBeans","Excel","Word","PowerPoint"],
                  "education":[
                    {"degree":"Certificate","fieldOfStudy":null,"institution":"Training provider",
                     "level":"CERTIFICATION","startDate":"2017-01","endDate":"2020-01"},
                    {"degree":"Technical diploma","fieldOfStudy":null,"institution":"Technical institute",
                     "level":"TECHNICIAN","startDate":"2018-01","endDate":"2020-01"},
                    {"degree":"Secondary diploma","fieldOfStudy":"Science","institution":null,
                     "level":"SECONDARY","startDate":"2016-01","endDate":"2017-01"}],
                  "experiences":[
                    {"jobTitle":"Intern","companyName":"Institute","startDate":"2020-05",
                     "endDate":"2020-06","current":false,"description":"Web project"},
                    {"jobTitle":"Freelancer","companyName":null,"startDate":"2018-01",
                     "endDate":"2020-01","current":false,"description":"Small projects"}],
                  "certifications":[{"name":"Certificate","issuer":"Training provider",
                    "issueDate":"2017-01-01","expirationDate":null,"credentialUrl":null}],
                  "languages":[{"name":"Arabe","level":"FLUENT"},
                    {"name":"Français","level":"ADVANCED"},{"name":"Anglais","level":"INTERMEDIATE"}]
                }
                """));

        var result = configuredInterpreter.analyze("Synthetic CV facts").result();

        assertThat(result.skills()).hasSize(25);
        assertThat(result.education()).hasSize(2).allSatisfy(item -> assertThat(item.level()).isNull());
        assertThat(result.experiences()).hasSize(1);
        assertThat(result.certifications()).hasSize(1);
        assertThat(result.languages()).hasSize(3);
        assertThat(new CvAnalysisResultParser(springMapper).parse(configuredInterpreter.json(result)))
                .isEqualTo(result);
        verify(provider).complete(any());
    }

    @Test
    void retriesInvalidOutputOnceWithoutReusingUntrustedResponse() {
        when(provider.complete(any())).thenReturn(response("untrusted invalid output"),
                response("{\"skills\":[\"Java\"]}"));

        var result = interpreter.analyze("CV facts");

        assertThat(result.result().skills()).containsExactly("Java");
        assertThat(result.identity()).isEqualTo(identity);
        var requests = ArgumentCaptor.forClass(AiChatRequest.class);
        verify(provider, times(2)).complete(requests.capture());
        var retry = requests.getAllValues().get(1);
        assertThat(retry.systemPrompt()).contains("previous response failed validation")
                .doesNotContain("untrusted invalid output");
        assertThat(retry.userPrompt()).isEqualTo(requests.getAllValues().getFirst().userPrompt());
    }

    @Test
    void stopsAfterTwoInvalidResponses() {
        when(provider.complete(any())).thenReturn(response("{\"unexpected\":true}"));

        assertThatThrownBy(() -> interpreter.analyze("CV facts"))
                .isInstanceOf(InvalidAiOutputException.class);
        verify(provider, times(2)).complete(any());
    }

    @Test
    void doesNotRetryProviderFailures() {
        when(provider.complete(any())).thenThrow(new AiProviderException("PROVIDER_TIMEOUT", true));

        assertThatThrownBy(() -> interpreter.analyze("CV facts")).isInstanceOf(AiProviderException.class);
        verify(provider).complete(any());
    }

    private AiChatResponse response(String content) { return new AiChatResponse(content, identity); }
}
