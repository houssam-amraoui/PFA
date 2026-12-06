package com.recruitai.access.service;

import com.recruitai.application.api.ApplicationCvAccess;
import com.recruitai.common.audit.AuditRecorder;
import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.api.CvDocumentOperations;
import com.recruitai.cv.api.CvDocumentOperations.CvDeletion;
import com.recruitai.cv.api.CvDocumentOperations.CvDownloadDescriptor;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class CvAccessService {
    private final CvDocumentOperations cvs;
    private final ApplicationCvAccess applications;
    private final AuditRecorder audits;
    private final CvDeletionCoordinator deletionCoordinator;

    public CvAccessService(CvDocumentOperations cvs, ApplicationCvAccess applications, AuditRecorder audits,
            CvDeletionCoordinator deletionCoordinator) {
        this.cvs = cvs; this.applications = applications; this.audits = audits;
        this.deletionCoordinator = deletionCoordinator;
    }

    public DownloadedCv download(UUID cvId, UUID userId, String role, UUID applicationId, String purpose) {
        CvDownloadDescriptor descriptor;
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("actorRole", role);
        switch (role) {
            case "CANDIDATE" -> {
                if (applicationId != null || purpose != null) throw validation("Candidate downloads do not accept context.");
                descriptor = cvs.ownedDownload(cvId, userId, role);
                metadata.put("accessType", "OWNER");
            }
            case "RECRUITER", "COMPANY_ADMIN" -> {
                if (applicationId == null) throw validation("applicationId is required for recruiter CV access.");
                if (purpose != null) throw validation("purpose is only accepted for platform administrator access.");
                if (!applications.canCompanyMemberDownload(userId, applicationId, cvId)) throw notFound();
                descriptor = cvs.authorizedDownload(cvId);
                metadata.put("accessType", "APPLICATION");
                metadata.put("applicationId", applicationId.toString());
            }
            case "PLATFORM_ADMIN" -> {
                String reason = purpose == null ? "" : purpose.trim();
                if (applicationId != null || reason.isEmpty() || reason.length() > 500)
                    throw validation("A purpose of 1 to 500 characters is required for platform administrator access.");
                descriptor = cvs.authorizedDownload(cvId);
                metadata.put("accessType", "PLATFORM_ADMIN");
                metadata.put("purpose", reason);
            }
            default -> throw new org.springframework.security.access.AccessDeniedException("CV access denied");
        }
        audits.record(userId, "CV_DOWNLOADED", "CV", cvId, metadata);
        Resource content = cvs.content(descriptor.storageKey());
        return new DownloadedCv(descriptor.originalFilename(), descriptor.mimeType(), descriptor.sizeBytes(), content);
    }

    public CvDeletion delete(UUID cvId, UUID userId, String role, long version) {
        if (!"CANDIDATE".equals(role)) throw new org.springframework.security.access.AccessDeniedException("Candidate access required");
        CvDeletion result = deletionCoordinator.markAndDetach(cvId, userId, role, version);
        try { cvs.cleanupDeletion(cvId); } catch (ApiException ignored) { /* pending cleanup remains recoverable */ }
        return result;
    }

    private static ApiException validation(String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", detail);
    }
    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "CV was not found.");
    }

    public record DownloadedCv(String originalFilename, String mimeType, long sizeBytes, Resource resource) {}
}
