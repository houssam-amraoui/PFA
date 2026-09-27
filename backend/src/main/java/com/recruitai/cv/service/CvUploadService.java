package com.recruitai.cv.service;

import com.recruitai.candidate.api.CandidateProfileCvAccess;
import com.recruitai.cv.dto.CvDtos.CvView;
import java.util.UUID;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class CvUploadService {
    private final CandidateProfileCvAccess profiles;
    private final CvUploadValidator validator;
    private final CvFileStorage storage;
    private final CvDocumentService documents;
    private final CvAnalysisDispatcher analyses;

    public CvUploadService(CandidateProfileCvAccess profiles, CvUploadValidator validator,
            CvFileStorage storage, CvDocumentService documents, CvAnalysisDispatcher analyses) {
        this.profiles = profiles; this.validator = validator; this.storage = storage;
        this.documents = documents; this.analyses = analyses;
    }

    public CvView upload(UUID userId, String role, MultipartFile upload) {
        var profile = profiles.requireOwned(userId, role);
        var file = validator.validate(upload);
        var stored = storage.store(file.extension(), file.content());
        try {
            CvView result = documents.persistUpload(profile.id(), profile.version(), file, stored);
            try { analyses.dispatch(result.latestAnalysis().id()); }
            catch (TaskRejectedException ignored) { /* Persisted PENDING work is recoverable by reconciliation. */ }
            return result;
        }
        catch (RuntimeException exception) {
            try { storage.delete(stored.storageKey()); } catch (RuntimeException ignored) { /* reconciliation handles remnants */ }
            throw exception;
        }
    }
}
