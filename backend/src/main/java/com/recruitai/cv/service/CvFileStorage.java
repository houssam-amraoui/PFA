package com.recruitai.cv.service;

import org.springframework.core.io.Resource;

interface CvFileStorage {
    StoredFile store(String extension, byte[] content);
    Resource load(String storageKey);
    void delete(String storageKey);

    record StoredFile(String storedFilename, String storageKey) {}
}
