package com.recruitai.matching.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.common.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;

class MatchingQueryParserTest {
    private final MatchingQueryParser parser = new MatchingQueryParser();

    @Test
    void parsesCandidateFiltersAndBoundedPagination() {
        var values = new LinkedMultiValueMap<String, String>();
        values.add("page", "2"); values.add("size", "25"); values.add("minScore", "72.5");
        values.add("workMode", "REMOTE"); values.add("educationLevel", "MASTER"); values.add("skill", " Spring   Boot ");
        var query = parser.candidate(values);
        assertThat(query.page()).isEqualTo(2); assertThat(query.size()).isEqualTo(25);
        assertThat(query.minScore()).isEqualByComparingTo("72.5");
        assertThat(query.workModes()).containsExactly(WorkMode.REMOTE);
        assertThat(query.educationLevels()).containsExactly(EducationLevel.MASTER);
        assertThat(query.skills()).containsExactly("spring boot");
    }

    @Test
    void rejectsUnknownAndInvalidRecruiterFilters() {
        var unknown = new LinkedMultiValueMap<String, String>(); unknown.add("unexpected", "x");
        assertThatThrownBy(() -> parser.recruiter(unknown)).isInstanceOf(ApiException.class);
        var invalid = new LinkedMultiValueMap<String, String>(); invalid.add("applicationStatus", "MAYBE");
        assertThatThrownBy(() -> parser.recruiter(invalid)).isInstanceOf(ApiException.class);
    }
}
