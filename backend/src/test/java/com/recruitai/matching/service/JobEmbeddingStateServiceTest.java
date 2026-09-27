package com.recruitai.matching.service;

import com.recruitai.ai.api.AiEmbeddingProvider;
import com.recruitai.ai.api.AiEmbeddingResponse;
import com.recruitai.ai.api.AiEmbeddingTarget;
import com.recruitai.ai.api.AiProviderIdentity;
import com.recruitai.job.api.JobChangeType;
import com.recruitai.job.api.JobChanged;
import com.recruitai.job.api.JobEmbeddingAccess;
import com.recruitai.job.api.JobStatus;
import com.recruitai.matching.config.EmbeddingProperties;
import com.recruitai.matching.entity.EmbeddingStatus;
import com.recruitai.matching.entity.JobEmbedding;
import com.recruitai.matching.repository.JobEmbeddingRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class JobEmbeddingStateServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-24T12:00:00Z");
    @Mock JobEmbeddingRepository repository;
    @Mock JobEmbeddingAccess jobs;
    @Mock JobEmbeddingInput inputs;
    @Mock AiEmbeddingProvider provider;
    private JobEmbeddingStateService service;
    private UUID jobId;

    @BeforeEach
    void setUp() {
        service = new JobEmbeddingStateService(repository, jobs, inputs, provider,
                new EmbeddingProperties(), Clock.fixed(NOW, ZoneOffset.UTC));
        jobId = UUID.randomUUID();
    }

    @Test
    void publishedJobCreatesPendingTargetAndCompletionRechecksRevision() {
        byte[] hash = new byte[32]; hash[0] = 4;
        var source = source();
        when(jobs.requireEmbeddingSource(jobId, 7)).thenReturn(source);
        when(inputs.render(source)).thenReturn(new JobEmbeddingInput.Input("job input", hash));
        when(provider.target()).thenReturn(new AiEmbeddingTarget(
                new AiProviderIdentity("openai", "embed"), "configured", 3));
        when(repository.lockByJobId(jobId)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(JobEmbedding.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UUID id = service.prepare(new JobChanged(jobId, UUID.randomUUID(), 7,
                JobStatus.PUBLISHED, JobChangeType.PUBLISHED, NOW)).orElseThrow();
        ArgumentCaptor<JobEmbedding> saved = ArgumentCaptor.forClass(JobEmbedding.class);
        verify(repository).saveAndFlush(saved.capture());
        JobEmbedding embedding = saved.getValue();
        assertThat(id).isEqualTo(embedding.id());

        UUID claim = UUID.randomUUID(); embedding.start(claim, NOW, NOW.plusSeconds(60));
        var work = new JobEmbeddingStateService.WorkClaim(embedding.id(), jobId, 7,
                "openai", "embed", "configured", 3, hash, claim);
        when(jobs.lockEmbeddingSource(jobId, 7)).thenReturn(source);
        when(repository.lockById(embedding.id())).thenReturn(Optional.of(embedding));
        assertThat(service.complete(work, new AiEmbeddingResponse(new float[]{1, 2, 3},
                new AiProviderIdentity("openai", "embed"), "configured", 3))).isTrue();
        assertThat(embedding.status()).isEqualTo(EmbeddingStatus.READY);
    }

    @Test
    void draftJobDoesNotCreateEmbedding() {
        assertThat(service.prepare(new JobChanged(jobId, UUID.randomUUID(), 7,
                JobStatus.DRAFT, JobChangeType.CONTENT_UPDATED, NOW))).isEmpty();
    }

    private JobEmbeddingAccess.EmbeddingSource source() {
        return new JobEmbeddingAccess.EmbeddingSource(jobId, 7, "Backend Engineer", "Build APIs",
                null, "MA", null, null, null, null, NOW.plusSeconds(3600), List.of(), List.of());
    }
}
