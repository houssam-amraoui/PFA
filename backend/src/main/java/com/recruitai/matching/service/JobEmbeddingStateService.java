package com.recruitai.matching.service;

import com.recruitai.ai.api.AiEmbeddingProvider;
import com.recruitai.ai.api.AiEmbeddingResponse;
import com.recruitai.job.api.JobChanged;
import com.recruitai.job.api.JobEmbeddingAccess;
import com.recruitai.job.api.JobStatus;
import com.recruitai.matching.config.EmbeddingProperties;
import com.recruitai.matching.entity.EmbeddingStatus;
import com.recruitai.matching.entity.JobEmbedding;
import com.recruitai.matching.repository.JobEmbeddingRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class JobEmbeddingStateService {
    private final JobEmbeddingRepository embeddings;
    private final JobEmbeddingAccess jobs;
    private final JobEmbeddingInput inputs;
    private final AiEmbeddingProvider provider;
    private final EmbeddingProperties properties;
    private final Clock clock;

    JobEmbeddingStateService(JobEmbeddingRepository embeddings, JobEmbeddingAccess jobs,
            JobEmbeddingInput inputs, AiEmbeddingProvider provider, EmbeddingProperties properties, Clock clock) {
        this.embeddings = embeddings; this.jobs = jobs; this.inputs = inputs;
        this.provider = provider; this.properties = properties; this.clock = clock;
    }

    @Transactional
    Optional<UUID> prepare(JobChanged event) {
        if (event.status() != JobStatus.PUBLISHED) return Optional.empty();
        return prepare(jobs.requireEmbeddingSource(event.jobId(), event.contentRevision()), true);
    }

    @Transactional
    Optional<UUID> reconcile(UUID embeddingId) {
        JobEmbedding snapshot = embeddings.findById(embeddingId).orElse(null);
        if (snapshot == null) return Optional.empty();
        return jobs.findEmbeddingSource(snapshot.jobId()).flatMap(source -> prepare(source, false));
    }

    @Transactional
    Optional<UUID> reconcile(JobEmbeddingAccess.EmbeddingSource source) {
        return prepare(source, false);
    }

    private Optional<UUID> prepare(JobEmbeddingAccess.EmbeddingSource source, boolean resetSameTarget) {
        var input = inputs.render(source); var target = provider.target();
        JobEmbedding embedding = embeddings.lockByJobId(source.jobId()).orElse(null);
        if (embedding != null && embedding.targets(source.contentRevision(), target.identity().provider(),
                target.identity().model(), target.modelRevision(), target.dimensions(), input.hash())) {
            if (embedding.status() == EmbeddingStatus.PENDING) return Optional.of(embedding.id());
            if (!resetSameTarget || embedding.status() == EmbeddingStatus.READY
                    || embedding.status() == EmbeddingStatus.PROCESSING) return Optional.empty();
        }
        Instant now = clock.instant();
        if (embedding == null) embedding = new JobEmbedding(source.jobId(), source.contentRevision(),
                target.identity().provider(), target.identity().model(), target.modelRevision(),
                target.dimensions(), input.hash(), now);
        else embedding.request(source.contentRevision(), target.identity().provider(), target.identity().model(),
                target.modelRevision(), target.dimensions(), input.hash(), now);
        return Optional.of(embeddings.saveAndFlush(embedding).id());
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    Optional<UUID> pendingId(JobChanged event) {
        if (event.status() != JobStatus.PUBLISHED) return Optional.empty();
        return embeddings.findByJobId(event.jobId()).filter(item -> item.status() == EmbeddingStatus.PENDING)
                .filter(item -> item.sourceRevision() == event.contentRevision()).map(JobEmbedding::id);
    }

    @Transactional
    Optional<WorkClaim> claim(UUID embeddingId) {
        JobEmbedding embedding = embeddings.lockById(embeddingId).orElse(null);
        if (embedding == null || embedding.status() != EmbeddingStatus.PENDING) return Optional.empty();
        UUID claim = UUID.randomUUID(); Instant now = clock.instant();
        embedding.start(claim, now, now.plus(properties.getLeaseDuration())); embeddings.saveAndFlush(embedding);
        return Optional.of(new WorkClaim(embedding.id(), embedding.jobId(), embedding.sourceRevision(),
                embedding.provider(), embedding.model(), embedding.modelRevision(), embedding.dimensions(),
                embedding.inputHash(), claim));
    }

    @Transactional
    boolean complete(WorkClaim work, AiEmbeddingResponse response) {
        jobs.lockEmbeddingSource(work.jobId(), work.sourceRevision());
        JobEmbedding embedding = embeddings.lockById(work.embeddingId()).orElse(null);
        if (embedding == null || !embedding.belongsTo(work.claimId()) || !matches(work, response)) return false;
        embedding.complete(work.claimId(), response.vector(), clock.instant()); embeddings.saveAndFlush(embedding);
        return true;
    }

    @Transactional
    boolean fail(WorkClaim work, String code) {
        JobEmbedding embedding = embeddings.lockById(work.embeddingId()).orElse(null);
        if (embedding == null || !embedding.belongsTo(work.claimId())) return false;
        embedding.fail(work.claimId(), code, clock.instant()); embeddings.saveAndFlush(embedding); return true;
    }

    private static boolean matches(WorkClaim work, AiEmbeddingResponse response) {
        return work.provider().equals(response.identity().provider()) && work.model().equals(response.identity().model())
                && work.modelRevision().equals(response.modelRevision()) && work.dimensions() == response.dimensions()
                && response.vector().length == work.dimensions();
    }

    record WorkClaim(UUID embeddingId, UUID jobId, long sourceRevision, String provider, String model,
            String modelRevision, int dimensions, byte[] inputHash, UUID claimId) {
        WorkClaim { inputHash = Arrays.copyOf(inputHash, inputHash.length); }
        @Override public byte[] inputHash() { return Arrays.copyOf(inputHash, inputHash.length); }
    }
}
