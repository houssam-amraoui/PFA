package com.recruitai.interview;

import com.recruitai.common.exception.ApiException;
import com.recruitai.interview.api.InterviewMode;
import com.recruitai.interview.service.InterviewInputValidator;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InterviewInputValidatorTest {
    private final InterviewInputValidator validator = new InterviewInputValidator();
    private final Instant now = Instant.parse("2026-09-26T08:00:00Z");

    @Test
    void acceptsFutureScheduleWhenIanaZoneAndExplicitOffsetAgree() {
        var command = validator.validate(OffsetDateTime.parse("2026-10-01T10:00:00+01:00"),
                "Africa/Casablanca", InterviewMode.PHONE, "Call +212 500 000", "  Bring examples.  ", now);

        assertThat(command.scheduledAt()).isEqualTo(Instant.parse("2026-10-01T09:00:00Z"));
        assertThat(command.locationOrUrl()).isEqualTo("Call +212 500 000");
        assertThat(command.instructions()).isEqualTo("Bring examples.");
    }

    @Test
    void rejectsOffsetMismatchAndUnsafeVideoUrl() {
        assertThatThrownBy(() -> validator.validate(OffsetDateTime.parse("2026-10-01T10:00:00Z"),
                "Africa/Casablanca", InterviewMode.PHONE, "Call details", null, now))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("VALIDATION_ERROR"));

        assertThatThrownBy(() -> validator.validate(OffsetDateTime.parse("2026-10-01T10:00:00+01:00"),
                "Africa/Casablanca", InterviewMode.VIDEO, "https://user:secret@example.com/meet", null, now))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void rejectsPastScheduleAndOversizedOnsiteDetails() {
        assertThatThrownBy(() -> validator.validate(OffsetDateTime.parse("2026-09-26T08:00:00Z"),
                "UTC", InterviewMode.ONSITE, "Office", null, now))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> validator.validate(OffsetDateTime.parse("2026-10-01T10:00:00Z"),
                "UTC", InterviewMode.ONSITE, "x".repeat(501), null, now))
                .isInstanceOf(ApiException.class);
    }
}
