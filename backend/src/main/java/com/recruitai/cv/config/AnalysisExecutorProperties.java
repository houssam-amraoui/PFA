package com.recruitai.cv.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties("recruitai.ai.analysis-executor")
@Validated
public class AnalysisExecutorProperties {
    @Positive private int corePoolSize = 2;
    @Positive private int maxPoolSize = 4;
    @Positive private int queueCapacity = 20;
    @Positive private int awaitTerminationSeconds = 30;

    public int getCorePoolSize() { return corePoolSize; }
    public void setCorePoolSize(int value) { corePoolSize = value; }
    public int getMaxPoolSize() { return maxPoolSize; }
    public void setMaxPoolSize(int value) { maxPoolSize = value; }
    public int getQueueCapacity() { return queueCapacity; }
    public void setQueueCapacity(int value) { queueCapacity = value; }
    public int getAwaitTerminationSeconds() { return awaitTerminationSeconds; }
    public void setAwaitTerminationSeconds(int value) { awaitTerminationSeconds = value; }

    @AssertTrue(message = "max-pool-size must be greater than or equal to core-pool-size")
    public boolean isPoolRangeValid() { return maxPoolSize >= corePoolSize; }
}
