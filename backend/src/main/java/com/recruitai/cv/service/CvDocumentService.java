package com.recruitai.cv.service;

import com.recruitai.candidate.api.CandidateProfileCvAccess;
import com.recruitai.candidate.api.CandidateProfileCvAccess.CandidateProfileReference;
import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.api.CvDocumentOperations;
import com.recruitai.cv.api.CvApplicationAccess;
import com.recruitai.cv.api.CvDashboardAccess;
import com.recruitai.cv.dto.CvDtos.*;
import com.recruitai.cv.entity.CvDocument;
import com.recruitai.cv.entity.CvAnalysis;
import com.recruitai.cv.entity.CvAnalysisStatus;
import com.recruitai.cv.repository.CvAnalysisRepository;
import com.recruitai.cv.repository.CvDocumentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CvDocumentService implements CvDocumentOperations, CvApplicationAccess, CvDashboardAccess {
    private final CvDocumentRepository documents;
    private final CvAnalysisRepository analyses;
    private final CandidateProfileCvAccess profiles;
    private final CvFileStorage storage;
    private final CvMetadataDeletion metadataDeletion;
    private final Clock clock;

    public CvDocumentService(CvDocumentRepository documents, CvAnalysisRepository analyses, CandidateProfileCvAccess profiles,
            CvFileStorage storage, CvMetadataDeletion metadataDeletion, Clock clock) {
        this.documents = documents; this.analyses = analyses; this.profiles = profiles; this.storage = storage;
        this.metadataDeletion = metadataDeletion; this.clock = clock;
    }

    @Transactional
    public CvView persistUpload(UUID profileId, long capturedProfileVersion, CvUploadValidator.ValidatedCvFile file,
            CvFileStorage.StoredFile stored) {
        Instant now = clock.instant();
        CvDocument document = new CvDocument(profileId, file.originalFilename(), stored.storedFilename(),
                stored.storageKey(), file.mimeType(), file.content().length, now);
        document = documents.saveAndFlush(document);
        CvAnalysis analysis = analyses.saveAndFlush(new CvAnalysis(document.id(), profileId, 1,
                capturedProfileVersion, now));
        return view(document, analysis);
    }

    @Transactional(readOnly = true)
    public PageResponse<CvView> list(UUID userId, String role, CvListQuery query) {
        CandidateProfileReference profile = profiles.requireOwned(userId, role);
        PageRequest pageable = PageRequest.of(query.page(), query.size(), sort(query));
        Page<CvDocument> page;
        if (!query.analysisStatuses().isEmpty() && !query.analysisStatuses().contains("PENDING")) {
            page = new PageImpl<>(List.of(), pageable, 0);
        } else if (query.primary() == null) {
            page = documents.findByCandidateProfileIdAndDeletionPendingAtIsNull(profile.id(), pageable);
        } else {
            page = documents.findByCandidateProfileIdAndDeletionPendingAtIsNullAndPrimary(
                    profile.id(), query.primary(), pageable);
        }
        return new PageResponse<>(page.stream().map(this::view).toList(), query.page(), query.size(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public CvDashboardAccess.Summary summary(UUID userId, String role) {
        CandidateProfileReference profile = profiles.requireOwned(userId, role);
        Page<CvDocument> page = documents.findByCandidateProfileIdAndDeletionPendingAtIsNull(
                profile.id(), PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "uploadedAt")
                        .and(Sort.by(Sort.Direction.ASC, "id"))));
        CvDashboardAccess.DashboardCv latest = page.isEmpty() ? null : dashboardView(view(page.getContent().getFirst()));
        UUID primaryCvId = documents.findByCandidateProfileIdAndDeletionPendingAtIsNullAndPrimary(
                profile.id(), true, PageRequest.of(0, 1)).stream().findFirst().map(CvDocument::id).orElse(null);
        return new CvDashboardAccess.Summary(page.getTotalElements(), primaryCvId,
                analyses.countLatestStatus(profile.id(), CvAnalysisStatus.PENDING.name()),
                analyses.countLatestStatus(profile.id(), CvAnalysisStatus.PROCESSING.name()),
                analyses.countLatestStatus(profile.id(), CvAnalysisStatus.COMPLETED.name()),
                analyses.countLatestStatus(profile.id(), CvAnalysisStatus.FAILED.name()), latest);
    }

    @Transactional(readOnly = true)
    public CvView getOwned(UUID cvId, UUID userId, String role) {
        CandidateProfileReference profile = profiles.requireOwned(userId, role);
        return view(documents.findByIdAndCandidateProfileId(cvId, profile.id()).orElseThrow(CvDocumentService::notFound));
    }

    @Override
    @Transactional
    public ApplicationCv lockOwnedAvailable(UUID cvId, UUID candidateProfileId) {
        CvDocument cv = documents.lockOwned(cvId, candidateProfileId)
                .orElseThrow(CvDocumentService::notFound);
        return applicationCv(active(cv));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<UUID, ApplicationCv> findByIds(java.util.Collection<UUID> cvIds) {
        if (cvIds.isEmpty()) return java.util.Map.of();
        return documents.findAllById(cvIds).stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                CvDocument::id, CvDocumentService::applicationCv));
    }

    @Transactional
    public PrimaryResponse selectPrimary(UUID cvId, UUID userId, String role, PrimaryRequest request) {
        if (!Boolean.TRUE.equals(request.primary()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "primary must be true.");
        CandidateProfileReference profile = profiles.lockOwned(userId, role, request.profileVersion());
        CvDocument selected = documents.lockOwned(cvId, profile.id()).orElseThrow(CvDocumentService::notFound);
        if (selected.deletionPendingAt() != null) throw deleting();
        if (selected.version() != request.version()) throw version();
        documents.clearOtherPrimary(profile.id(), selected.id());
        selected.selectPrimary();
        profiles.primaryCvChanged(profile.id(), clock.instant());
        CvDocument saved = documents.saveAndFlush(selected);
        CandidateProfileReference updated = profiles.requireOwned(userId, role);
        return new PrimaryResponse(view(saved), updated.version());
    }

    @Override
    @Transactional(readOnly = true)
    public CvDownloadDescriptor ownedDownload(UUID cvId, UUID userId, String role) {
        CandidateProfileReference profile = profiles.requireOwned(userId, role);
        CvDocument cv = documents.findByIdAndCandidateProfileId(cvId, profile.id()).orElseThrow(CvDocumentService::notFound);
        return descriptor(active(cv));
    }

    @Override
    @Transactional(readOnly = true)
    public CvDownloadDescriptor authorizedDownload(UUID cvId) {
        return descriptor(active(documents.findById(cvId).orElseThrow(CvDocumentService::notFound)));
    }

    @Override
    public Resource content(String storageKey) { return storage.load(storageKey); }

    @Override
    @Transactional
    public CvDeletion markOwnedDeletion(UUID cvId, UUID userId, String role, long expectedVersion, boolean retained) {
        CandidateProfileReference profile = profiles.lockOwned(userId, role, profiles.requireOwned(userId, role).version());
        CvDocument cv = documents.lockOwned(cvId, profile.id()).orElseThrow(CvDocumentService::notFound);
        if (cv.deletionPendingAt() != null) return deletion(cv, profile.sourceAnalysisId());
        if (cv.version() != expectedVersion) throw version();
        if (retained) throw new ApiException(HttpStatus.CONFLICT, "CV_RETAINED_BY_APPLICATION",
                "This CV is retained by an application and cannot be deleted.");
        boolean wasPrimary = cv.primary();
        cv.markDeletionPending(clock.instant());
        if (wasPrimary) profiles.primaryCvChanged(profile.id(), clock.instant());
        return deletion(documents.saveAndFlush(cv), profile.sourceAnalysisId());
    }

    @Override
    public void cleanupDeletion(UUID cvId) {
        CvDocument cv = documents.findById(cvId).filter(item -> item.deletionPendingAt() != null).orElse(null);
        if (cv == null) return;
        storage.delete(cv.storageKey());
        metadataDeletion.removePending(cvId);
    }

    private CvView view(CvDocument cv) {
        CvAnalysis latest = analyses.findFirstByCvDocumentIdOrderByAttemptNumberDesc(cv.id()).orElse(null);
        return view(cv, latest);
    }

    private CvView view(CvDocument cv, CvAnalysis analysis) {
        boolean active = cv.deletionPendingAt() == null;
        UUID lastCompleted = analyses.findFirstByCvDocumentIdAndStatusOrderByAttemptNumberDesc(
                cv.id(), CvAnalysisStatus.COMPLETED).map(CvAnalysis::id).orElse(null);
        boolean running = analysis != null && (analysis.status() == CvAnalysisStatus.PENDING
                || analysis.status() == CvAnalysisStatus.PROCESSING);
        return new CvView(cv.id(), cv.version(), cv.originalFilename(), cv.mimeType(), cv.sizeBytes(),
                cv.uploadedAt(), cv.primary(), active ? "ACTIVE" : "PENDING",
                analysis == null ? null : new AnalysisSummary(analysis.id(), analysis.attemptNumber(), analysis.status().name(),
                        analysis.createdAt(), analysis.startedAt(), analysis.completedAt()),
                lastCompleted, new Capabilities(active, active && !cv.primary(), active && !running, active, null));
    }

    private static CvDashboardAccess.DashboardCv dashboardView(CvView value) {
        CvDashboardAccess.DashboardAnalysis analysis = value.latestAnalysis() == null ? null
                : new CvDashboardAccess.DashboardAnalysis(value.latestAnalysis().id(), value.latestAnalysis().attempt(),
                        value.latestAnalysis().status(), value.latestAnalysis().createdAt(),
                        value.latestAnalysis().startedAt(), value.latestAnalysis().completedAt());
        CvDashboardAccess.DashboardCapabilities capabilities = new CvDashboardAccess.DashboardCapabilities(
                value.capabilities().canDownload(), value.capabilities().canSetPrimary(),
                value.capabilities().canReanalyze(), value.capabilities().canDelete(),
                value.capabilities().deleteBlockedReason());
        return new CvDashboardAccess.DashboardCv(value.id(), value.version(), value.originalFilename(),
                value.mimeType(), value.sizeBytes(), value.uploadedAt(), value.primary(), value.deletionState(),
                analysis, value.lastCompletedAnalysisId(), capabilities);
    }

    private static Sort sort(CvListQuery query) {
        String property = query.sortField().equals("originalFilename") ? "originalFilename" : "uploadedAt";
        Sort.Direction direction = query.sortDirection().equals("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(direction, property).and(Sort.by(Sort.Direction.ASC, "id"));
    }
    private static CvDocument active(CvDocument cv) { if (cv.deletionPendingAt() != null) throw deleting(); return cv; }
    private static CvDownloadDescriptor descriptor(CvDocument cv) {
        return new CvDownloadDescriptor(cv.id(), cv.originalFilename(), cv.mimeType(), cv.sizeBytes(), cv.storageKey());
    }
    private static ApplicationCv applicationCv(CvDocument cv) {
        return new ApplicationCv(cv.id(), cv.candidateProfileId(), cv.originalFilename(),
                cv.mimeType(), cv.sizeBytes());
    }
    private static CvDeletion deletion(CvDocument cv, UUID sourceAnalysisId) {
        return new CvDeletion(cv.id(), "PENDING", cv.deletionPendingAt(), cv.candidateProfileId(), sourceAnalysisId);
    }
    private static ApiException notFound() { return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "CV was not found."); }
    private static ApiException deleting() { return new ApiException(HttpStatus.CONFLICT, "CV_DELETING", "The CV is being deleted."); }
    private static ApiException version() { return new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "The CV changed. Refresh before retrying."); }
}
