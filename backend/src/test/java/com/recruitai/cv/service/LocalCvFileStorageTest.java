package com.recruitai.cv.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.config.CvProperties;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalCvFileStorageTest {
    @TempDir Path directory;

    @Test
    void storesGeneratedNamesInsideRootAndRejectsTraversalKeys() throws Exception {
        CvProperties properties = new CvProperties();
        properties.setStorageRoot(directory);
        LocalCvFileStorage storage = new LocalCvFileStorage(properties);

        var stored = storage.store("pdf", "%PDF-1".getBytes());

        assertThat(stored.storedFilename()).matches("[0-9a-f-]{36}\\.pdf");
        assertThat(Files.readAllBytes(directory.resolve(stored.storageKey()))).isEqualTo("%PDF-1".getBytes());
        assertThatThrownBy(() -> storage.load("../outside.pdf")).isInstanceOf(ApiException.class);
        storage.delete(stored.storageKey());
        assertThat(directory.resolve(stored.storageKey())).doesNotExist();
    }
}
