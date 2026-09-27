package com.recruitai.cv.config;

import java.nio.file.Path;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties("recruitai.cv")
@Validated
public class CvProperties {
    @NotNull
    private Path storageRoot = Path.of("var", "recruitai", "cvs");
    @Positive
    private long maxBytes = 10L * 1024 * 1024;
    @Positive
    private long maxDocxExpandedBytes = 50L * 1024 * 1024;
    @Positive
    private int maxDocxEntries = 10_000;
    @Positive
    private int maxExtractedCharacters = 500_000;

    public Path getStorageRoot() { return storageRoot; }
    public void setStorageRoot(Path storageRoot) { this.storageRoot = storageRoot; }
    public long getMaxBytes() { return maxBytes; }
    public void setMaxBytes(long maxBytes) { this.maxBytes = maxBytes; }
    public long getMaxDocxExpandedBytes() { return maxDocxExpandedBytes; }
    public void setMaxDocxExpandedBytes(long value) { this.maxDocxExpandedBytes = value; }
    public int getMaxDocxEntries() { return maxDocxEntries; }
    public void setMaxDocxEntries(int value) { this.maxDocxEntries = value; }
    public int getMaxExtractedCharacters() { return maxExtractedCharacters; }
    public void setMaxExtractedCharacters(int value) { this.maxExtractedCharacters = value; }
}
