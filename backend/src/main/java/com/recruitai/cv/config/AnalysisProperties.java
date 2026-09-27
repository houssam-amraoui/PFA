package com.recruitai.cv.config;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("recruitai.ai.analysis")
public class AnalysisProperties {
    @NotNull private Duration leaseDuration = Duration.ofMinutes(5);
    @PositiveOrZero private int reconciliationMaxRetries = 2;
    @Positive private int reconciliationBatchSize = 20;
    @NotNull private Duration reconciliationInitialDelay = Duration.ofSeconds(10);
    @NotNull private Duration reconciliationDelay = Duration.ofSeconds(30);

    public Duration getLeaseDuration() { return leaseDuration; }
    public void setLeaseDuration(Duration leaseDuration) {
        if (leaseDuration == null || leaseDuration.isZero() || leaseDuration.isNegative())
            throw new IllegalArgumentException("Analysis lease duration must be positive");
        this.leaseDuration = leaseDuration;
    }
    public int getReconciliationMaxRetries() { return reconciliationMaxRetries; }
    public void setReconciliationMaxRetries(int value) { reconciliationMaxRetries = value; }
    public int getReconciliationBatchSize() { return reconciliationBatchSize; }
    public void setReconciliationBatchSize(int value) { reconciliationBatchSize = value; }
    public Duration getReconciliationInitialDelay() { return reconciliationInitialDelay; }
    public void setReconciliationInitialDelay(Duration value) { reconciliationInitialDelay = positive(value); }
    public Duration getReconciliationDelay() { return reconciliationDelay; }
    public void setReconciliationDelay(Duration value) { reconciliationDelay = positive(value); }
    private static Duration positive(Duration value) {
        if (value == null || value.isZero() || value.isNegative())
            throw new IllegalArgumentException("Analysis reconciliation delay must be positive");
        return value;
    }
}
