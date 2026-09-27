package com.recruitai.application.api;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Application state and identity exposed to the interview module. */
public interface ApplicationInterviewAccess {
    InterviewApplication schedule(UUID applicationId, UUID actorUserId, String authenticatedRole,
            long expectedVersion, Instant changedAt);

    InterviewApplication lockForRecruiter(UUID applicationId, UUID actorUserId, String authenticatedRole);

    InterviewApplication lockForCandidate(UUID applicationId, UUID actorUserId, String authenticatedRole);

    InterviewApplication requireForRecruiter(UUID applicationId, UUID actorUserId, String authenticatedRole);

    InterviewApplication requireForCandidate(UUID applicationId, UUID actorUserId, String authenticatedRole);

    UUID requireCandidateProfileId(UUID actorUserId, String authenticatedRole);

    Map<UUID, InterviewApplication> findByIds(Collection<UUID> applicationIds);

    record InterviewApplication(UUID id, long version, ApplicationStatus status,
            UUID candidateProfileId, UUID candidateUserId, String candidateDisplayName,
            UUID jobId, String jobTitle, UUID companyId, String companyName) {}
}
