package com.recruitai.job.api;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Immutable job/company data exposed to application submission and candidate reads. */
public interface JobApplicationAccess {
    ApplicationJob lockEligibleForSubmission(UUID jobId, Instant now);
    Map<UUID, ApplicationJob> findByIds(Collection<UUID> jobIds);

    record ApplicationJob(UUID id, UUID companyId, String title, String companyName) {}
}
