package com.recruitai.interview;

import com.recruitai.interview.api.CandidateResponse;
import com.recruitai.interview.api.InterviewMode;
import com.recruitai.interview.entity.Interview;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InterviewEntityTest {
    private static final Instant CREATED = Instant.parse("2026-09-26T08:00:00Z");

    @Test
    void instructionOnlyEditPreservesResponseWhileMaterialEditResetsIt() {
        Interview interview = interview();
        interview.respond(CandidateResponse.ACCEPTED, 0, CREATED.plusSeconds(60));

        boolean instructionsOnly = interview.update(interview.scheduledAt(), interview.timeZone(),
                interview.mode(), interview.locationOrUrl(), "Updated instructions", CREATED.plusSeconds(120));
        assertThat(instructionsOnly).isFalse();
        assertThat(interview.candidateResponse()).isEqualTo(CandidateResponse.ACCEPTED);
        assertThat(interview.responseRequestVersion()).isZero();

        boolean material = interview.update(interview.scheduledAt().plusSeconds(3600), interview.timeZone(),
                interview.mode(), interview.locationOrUrl(), "Updated instructions", CREATED.plusSeconds(180));
        assertThat(material).isTrue();
        assertThat(interview.candidateResponse()).isEqualTo(CandidateResponse.PENDING);
        assertThat(interview.respondedAt()).isNull();
        assertThat(interview.responseRequestVersion()).isNull();
    }

    private Interview interview() {
        return new Interview(UUID.randomUUID(), UUID.randomUUID(), CREATED.plusSeconds(7200),
                "UTC", InterviewMode.VIDEO, "https://example.com/meeting", null, CREATED);
    }
}
