package com.recruitai.candidate.api;

import java.util.Set;
import java.util.UUID;

/** Bounded candidate profile readiness data exposed to dashboard composition. */
public interface CandidateDashboardAccess {
    ProfileSummary profile(UUID userId, String authenticatedRole);

    enum MissingSection { BASICS, PROFESSIONAL, PREFERENCES }

    record ProfileSummary(UUID profileId, long version, Set<MissingSection> missingSections) {}
}
