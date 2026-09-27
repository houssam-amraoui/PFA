package com.recruitai.matching.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("recruitai.ai.embedding")
public class EmbeddingProperties {
    @NotNull private Duration leaseDuration = Duration.ofMinutes(5);
    @NotBlank private String inputTemplateVersion = "candidate-profile-v1";
    @NotBlank private String jobInputTemplateVersion = "job-v1";
    @NotNull private Duration reconciliationInitialDelay = Duration.ofSeconds(15);
    @NotNull private Duration reconciliationDelay = Duration.ofSeconds(30);
    @Positive private int reconciliationBatchSize = 20;
    public Duration getLeaseDuration() { return leaseDuration; }
    public void setLeaseDuration(Duration leaseDuration) { this.leaseDuration = leaseDuration; }
    public String getInputTemplateVersion() { return inputTemplateVersion; }
    public void setInputTemplateVersion(String inputTemplateVersion) { this.inputTemplateVersion = inputTemplateVersion; }
    public String getJobInputTemplateVersion() { return jobInputTemplateVersion; }
    public void setJobInputTemplateVersion(String value) { jobInputTemplateVersion = value; }
    public Duration getReconciliationInitialDelay() { return reconciliationInitialDelay; }
    public void setReconciliationInitialDelay(Duration value) { reconciliationInitialDelay = positive(value, "initial delay"); }
    public Duration getReconciliationDelay() { return reconciliationDelay; }
    public void setReconciliationDelay(Duration value) { reconciliationDelay = positive(value, "delay"); }
    public int getReconciliationBatchSize() { return reconciliationBatchSize; }
    public void setReconciliationBatchSize(int value) { reconciliationBatchSize = value; }
    private static Duration positive(Duration value, String name) {
        if (value == null || value.isZero() || value.isNegative())
            throw new IllegalArgumentException("Embedding reconciliation " + name + " must be positive");
        return value;
    }
}
