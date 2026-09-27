package com.recruitai.cv.config;

import java.util.concurrent.ThreadPoolExecutor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import static org.assertj.core.api.Assertions.assertThat;

class AnalysisExecutorConfigurationTest {
    @Test
    void createsConfiguredBoundedExecutor() {
        new ApplicationContextRunner().withUserConfiguration(CvConfiguration.class)
                .withPropertyValues(
                        "recruitai.ai.analysis-executor.core-pool-size=1",
                        "recruitai.ai.analysis-executor.max-pool-size=2",
                        "recruitai.ai.analysis-executor.queue-capacity=3")
                .run(context -> {
                    ThreadPoolTaskExecutor executor = context.getBean("cvAnalysisExecutor", ThreadPoolTaskExecutor.class);
                    ThreadPoolExecutor pool = executor.getThreadPoolExecutor();
                    assertThat(pool.getCorePoolSize()).isEqualTo(1);
                    assertThat(pool.getMaximumPoolSize()).isEqualTo(2);
                    assertThat(pool.getQueue().remainingCapacity()).isEqualTo(3);
                    assertThat(pool.getRejectedExecutionHandler()).isInstanceOf(ThreadPoolExecutor.AbortPolicy.class);
                });
    }

    @Test
    void rejectsAnInvalidPoolRange() {
        new ApplicationContextRunner().withUserConfiguration(CvConfiguration.class)
                .withPropertyValues(
                        "recruitai.ai.analysis-executor.core-pool-size=3",
                        "recruitai.ai.analysis-executor.max-pool-size=2")
                .run(context -> assertThat(context).hasFailed());
    }
}
