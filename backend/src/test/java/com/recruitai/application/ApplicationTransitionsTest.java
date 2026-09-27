package com.recruitai.application;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.application.service.ApplicationTransitions;
import com.recruitai.application.entity.JobApplication;
import com.recruitai.common.exception.ApiException;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationTransitionsTest {
    @Test
    void acceptsOnlyDocumentedRecruiterTransitions() {
        for (ApplicationStatus current : ApplicationStatus.values()) {
            for (ApplicationStatus next : ApplicationStatus.values()) {
                boolean allowed = switch (current) {
                    case SUBMITTED -> Set.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.REJECTED).contains(next);
                    case UNDER_REVIEW -> Set.of(ApplicationStatus.SHORTLISTED, ApplicationStatus.REJECTED).contains(next);
                    case SHORTLISTED, INTERVIEW -> Set.of(ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED).contains(next);
                    default -> false;
                };
                if (allowed) {
                    assertThatCode(() -> ApplicationTransitions.requireRecruiterTransition(current, next))
                            .doesNotThrowAnyException();
                } else {
                    assertInvalid(() -> ApplicationTransitions.requireRecruiterTransition(current, next));
                }
            }
        }
        assertThat(ApplicationTransitions.recruiterTransitions(ApplicationStatus.SHORTLISTED))
                .doesNotContain(ApplicationStatus.INTERVIEW);
    }

    @Test
    void withdrawalAndSchedulingHaveSeparateDocumentedRules() {
        for (ApplicationStatus status : ApplicationStatus.values()) {
            boolean withdrawable = Set.of(ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW,
                    ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW).contains(status);
            assertThat(ApplicationTransitions.canWithdraw(status)).isEqualTo(withdrawable);
            if (withdrawable) assertThatCode(() -> ApplicationTransitions.requireWithdrawal(status)).doesNotThrowAnyException();
            else assertInvalid(() -> ApplicationTransitions.requireWithdrawal(status));

            boolean schedulable = status == ApplicationStatus.SHORTLISTED || status == ApplicationStatus.INTERVIEW;
            if (schedulable) assertThatCode(() -> ApplicationTransitions.requireInterviewScheduling(status)).doesNotThrowAnyException();
            else assertInvalid(() -> ApplicationTransitions.requireInterviewScheduling(status));
        }
    }

    @Test
    void aggregateCannotBypassTransitionPolicy() {
        JobApplication application = new JobApplication(java.util.UUID.randomUUID(), java.util.UUID.randomUUID(),
                java.util.UUID.randomUUID(), null, java.time.Instant.parse("2026-09-26T08:00:00Z"));
        assertInvalid(() -> application.transitionByRecruiter(ApplicationStatus.ACCEPTED,
                java.time.Instant.parse("2026-09-26T09:00:00Z")));
        application.transitionByRecruiter(ApplicationStatus.UNDER_REVIEW,
                java.time.Instant.parse("2026-09-26T09:00:00Z"));
        assertThat(application.currentStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
    }

    private static void assertInvalid(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(ApiException.class,
                exception -> assertThat(exception.code()).isEqualTo("INVALID_APPLICATION_TRANSITION"));
    }
}
