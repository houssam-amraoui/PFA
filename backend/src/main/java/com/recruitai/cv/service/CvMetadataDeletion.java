package com.recruitai.cv.service;

import com.recruitai.cv.repository.CvDocumentRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CvMetadataDeletion {
    private final CvDocumentRepository documents;
    public CvMetadataDeletion(CvDocumentRepository documents) { this.documents = documents; }

    @Transactional
    public void removePending(UUID id) {
        documents.findById(id).filter(cv -> cv.deletionPendingAt() != null).ifPresent(documents::delete);
    }
}
