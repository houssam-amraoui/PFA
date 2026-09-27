package com.recruitai.job;

import com.recruitai.common.exception.ApiException;
import com.recruitai.job.service.JobQueryParser;
import org.junit.jupiter.api.Test;
import org.springframework.util.LinkedMultiValueMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JobQueryParserTest {
    private final JobQueryParser parser = new JobQueryParser();

    @Test
    void parsesRepeatedFiltersAndAllowlistedSort() {
        var parameters = new LinkedMultiValueMap<String, String>();
        parameters.add("workMode", "REMOTE");
        parameters.add("workMode", "HYBRID");
        parameters.add("skill", " Spring   Boot ");
        parameters.add("sort", "title,asc");
        parameters.add("page", "2");

        var result = parser.publicQuery(parameters);

        assertThat(result.workModes()).extracting(Enum::name).containsExactlyInAnyOrder("REMOTE", "HYBRID");
        assertThat(result.skills()).containsExactly("spring boot");
        assertThat(result.sortField()).isEqualTo("title");
        assertThat(result.page()).isEqualTo(2);
    }

    @Test
    void rejectsUnknownDuplicateAndInvalidRangeParameters() {
        var unknown = new LinkedMultiValueMap<String, String>();
        unknown.add("ownerId", "hidden");
        assertThatThrownBy(() -> parser.publicQuery(unknown)).isInstanceOf(ApiException.class);

        var duplicate = new LinkedMultiValueMap<String, String>();
        duplicate.add("page", "0");
        duplicate.add("page", "1");
        assertThatThrownBy(() -> parser.publicQuery(duplicate)).isInstanceOf(ApiException.class);

        var range = new LinkedMultiValueMap<String, String>();
        range.add("minExperience", "5");
        range.add("maxExperience", "2");
        assertThatThrownBy(() -> parser.publicQuery(range)).isInstanceOf(ApiException.class);
    }
}
