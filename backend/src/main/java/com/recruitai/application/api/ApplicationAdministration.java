package com.recruitai.application.api;

import java.util.Map;

/** Application-owned aggregate counts for platform administration. */
public interface ApplicationAdministration {
    Counts counts();
    record Counts(long total, Map<ApplicationStatus, Long> byStatus) {}
}
