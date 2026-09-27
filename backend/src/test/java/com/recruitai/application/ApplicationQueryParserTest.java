package com.recruitai.application;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.application.service.ApplicationQueryParser;
import com.recruitai.common.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationQueryParserTest {
    private final ApplicationQueryParser parser = new ApplicationQueryParser();

    @Test
    void parsesRepeatedStatusesAndDocumentedDefaultSorts() {
        var parameters = new LinkedMultiValueMap<String, String>();
        parameters.add("status", "SUBMITTED");
        parameters.add("status", "UNDER_REVIEW");

        var list = parser.candidate(parameters);
        var recruiter = parser.recruiter(parameters);
        var history = parser.history(new LinkedMultiValueMap<>());
        var notes = parser.notes(new LinkedMultiValueMap<>());

        assertThat(list.statuses()).containsExactlyInAnyOrder(
                ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW);
        assertThat(list.sortField()).isEqualTo("submittedAt");
        assertThat(list.sortDirection()).isEqualTo("desc");
        assertThat(recruiter.statuses()).containsExactlyInAnyOrder(
                ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW);
        assertThat(recruiter.sortField()).isEqualTo("submittedAt");
        assertThat(history.sortDirection()).isEqualTo("asc");
        assertThat(notes.sortField()).isEqualTo("createdAt");
        assertThat(notes.sortDirection()).isEqualTo("desc");
    }

    @Test
    void rejectsUnsupportedStatusAndSort() {
        var parameters = new LinkedMultiValueMap<String, String>();
        parameters.add("status", "UNKNOWN");
        assertThatThrownBy(() -> parser.candidate(parameters)).isInstanceOf(ApiException.class);

        var history = new LinkedMultiValueMap<String, String>();
        history.add("sort", "submittedAt,desc");
        assertThatThrownBy(() -> parser.history(history)).isInstanceOf(ApiException.class);

        var notes = new LinkedMultiValueMap<String, String>();
        notes.add("sort", "content,asc");
        assertThatThrownBy(() -> parser.notes(notes)).isInstanceOf(ApiException.class);
    }
}
