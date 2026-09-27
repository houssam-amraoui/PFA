package com.recruitai.cv.api;

import java.time.Instant;
import java.util.UUID;

/** Active CV counts and the single latest CV exposed to candidate dashboards. */
public interface CvDashboardAccess {
    Summary summary(UUID userId, String authenticatedRole);

    record Summary(long total, UUID primaryCvId, long pending, long processing,
                   long completed, long failed, DashboardCv latest) {}
    record DashboardCv(UUID id, long version, String originalFilename, String mimeType,
                  long sizeBytes, Instant uploadedAt, boolean primary, String deletionState,
                  DashboardAnalysis latestAnalysis, UUID lastCompletedAnalysisId,
                  DashboardCapabilities capabilities) {}
    record DashboardAnalysis(UUID id, int attempt, String status, Instant createdAt,
                           Instant startedAt, Instant completedAt) {}
    record DashboardCapabilities(boolean canDownload, boolean canSetPrimary, boolean canReanalyze,
                        boolean canDelete, String deleteBlockedReason) {}
}
