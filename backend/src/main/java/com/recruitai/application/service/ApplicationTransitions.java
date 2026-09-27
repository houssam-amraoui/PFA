package com.recruitai.application.service;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.common.exception.ApiException;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;

public final class ApplicationTransitions {
    private static final Map<ApplicationStatus, Set<ApplicationStatus>> RECRUITER = Map.of(
            ApplicationStatus.SUBMITTED, Set.of(ApplicationStatus.UNDER_REVIEW, ApplicationStatus.REJECTED),
            ApplicationStatus.UNDER_REVIEW, Set.of(ApplicationStatus.SHORTLISTED, ApplicationStatus.REJECTED),
            ApplicationStatus.SHORTLISTED, Set.of(ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED),
            ApplicationStatus.INTERVIEW, Set.of(ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED));
    private static final Set<ApplicationStatus> WITHDRAWABLE = Set.of(
            ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW,
            ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW);

    private ApplicationTransitions() {}

    public static Set<ApplicationStatus> recruiterTransitions(ApplicationStatus current) {
        return RECRUITER.getOrDefault(current, Set.of());
    }

    public static void requireRecruiterTransition(ApplicationStatus current, ApplicationStatus next) {
        if (!recruiterTransitions(current).contains(next)) throw invalid();
    }

    public static void requireWithdrawal(ApplicationStatus current) {
        if (!WITHDRAWABLE.contains(current)) throw invalid();
    }

    public static void requireInterviewScheduling(ApplicationStatus current) {
        if (current != ApplicationStatus.SHORTLISTED && current != ApplicationStatus.INTERVIEW) throw invalid();
    }

    public static boolean canWithdraw(ApplicationStatus current) {
        return WITHDRAWABLE.contains(current);
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.CONFLICT, "INVALID_APPLICATION_TRANSITION",
                "The application status transition is not allowed.");
    }
}
