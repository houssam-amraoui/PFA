package com.recruitai.matching.service;

import com.recruitai.ai.api.AiEmbeddingProvider;
import com.recruitai.ai.api.AiEmbeddingResponse;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.cv.api.CandidateAnalysisAdopted;
import com.recruitai.candidate.api.CandidateProfileChanged;
import com.recruitai.matching.config.EmbeddingProperties;
import com.recruitai.matching.entity.CandidateEmbedding;
import com.recruitai.matching.entity.EmbeddingStatus;
import com.recruitai.matching.repository.CandidateEmbeddingRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class CandidateEmbeddingStateService {
    private final CandidateEmbeddingRepository embeddings;
    private final CandidateAnalysisProfileAccess profiles;
    private final CandidateEmbeddingInput inputs;
    private final AiEmbeddingProvider provider;
    private final EmbeddingProperties properties;
    private final Clock clock;

    CandidateEmbeddingStateService(CandidateEmbeddingRepository embeddings, CandidateAnalysisProfileAccess profiles,
            CandidateEmbeddingInput inputs, AiEmbeddingProvider provider, EmbeddingProperties properties, Clock clock) {
        this.embeddings = embeddings; this.profiles = profiles; this.inputs = inputs;
        this.provider = provider; this.properties = properties; this.clock = clock;
    }

    @Transactional
    Optional<UUID> prepare(CandidateAnalysisAdopted event) {
        var source = profiles.requireEmbeddingSource(event.profileId(), event.analysisId(), event.profileRevision());
        return prepare(source, true);
    }

    @Transactional
    Optional<UUID> prepare(CandidateProfileChanged event) {
        return profiles.findEmbeddingSource(event.profileId()).flatMap(source -> prepare(source, true));
    }

    @Transactional
    Optional<UUID> reconcile(UUID embeddingId) {
        CandidateEmbedding snapshot = embeddings.findById(embeddingId).orElse(null);
        if (snapshot == null) return Optional.empty();
        return profiles.findEmbeddingSource(snapshot.candidateProfileId())
                .flatMap(source -> prepare(source, false));
    }

    @Transactional
    Optional<UUID> reconcile(CandidateAnalysisProfileAccess.EmbeddingSource source) {
        return prepare(source, false);
    }

    private Optional<UUID> prepare(CandidateAnalysisProfileAccess.EmbeddingSource source, boolean resetSameTarget) {
        var input = inputs.render(source);
        var target = provider.target();
        CandidateEmbedding embedding = embeddings.lockByProfileId(source.profileId()).orElse(null);
        if (embedding != null && embedding.targets(source.sourceAnalysisId(), source.profileRevision(),
                target.identity().provider(), target.identity().model(), target.modelRevision(),
                target.dimensions(), input.hash())) {
            if (embedding.status() == EmbeddingStatus.PENDING) return Optional.of(embedding.id());
            if (!resetSameTarget || embedding.status() == EmbeddingStatus.READY
                    || embedding.status() == EmbeddingStatus.PROCESSING) return Optional.empty();
        }
        Instant now = clock.instant();
        if (embedding == null) {
            embedding = new CandidateEmbedding(source.profileId(), source.sourceAnalysisId(), source.profileRevision(),
                    target.identity().provider(), target.identity().model(), target.modelRevision(),
                    target.dimensions(), input.hash(), now);
        } else {
            embedding.request(source.sourceAnalysisId(), source.profileRevision(), target.identity().provider(),
                    target.identity().model(), target.modelRevision(), target.dimensions(), input.hash(), now);
        }
        return Optional.of(embeddings.saveAndFlush(embedding).id());
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    Optional<UUID> pendingId(CandidateAnalysisAdopted event) {
        return embeddings.findByCandidateProfileId(event.profileId())
                .filter(item -> item.status() == EmbeddingStatus.PENDING)
                .filter(item -> item.sourceAnalysisId().equals(event.analysisId())
                        && item.sourceRevision() == event.profileRevision())
                .map(CandidateEmbedding::id);
    }

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    Optional<UUID> pendingId(CandidateProfileChanged event) {
        return embeddings.findByCandidateProfileId(event.profileId())
                .filter(item -> item.status() == EmbeddingStatus.PENDING && item.sourceRevision() == event.profileRevision())
                .map(CandidateEmbedding::id);
    }

    @Transactional
    Optional<WorkClaim> claim(UUID embeddingId) {
        CandidateEmbedding embedding = embeddings.lockById(embeddingId).orElse(null);
        if (embedding == null || embedding.status() != EmbeddingStatus.PENDING) return Optional.empty();
        UUID claim = UUID.randomUUID(); Instant now = clock.instant();
        embedding.start(claim, now, now.plus(properties.getLeaseDuration()));
        embeddings.saveAndFlush(embedding);
        return Optional.of(new WorkClaim(embedding.id(), embedding.candidateProfileId(), embedding.sourceAnalysisId(),
                embedding.sourceRevision(), embedding.provider(), embedding.model(), embedding.modelRevision(),
                embedding.dimensions(), embedding.inputHash(), claim));
    }

    @Transactional
    boolean complete(WorkClaim work, AiEmbeddingResponse response) {
        profiles.lockEmbeddingSource(work.profileId(), work.analysisId(), work.sourceRevision());
        CandidateEmbedding embedding = embeddings.lockById(work.embeddingId()).orElse(null);
        if (embedding == null || !embedding.belongsTo(work.claimId()) || !matches(work, response)) return false;
        embedding.complete(work.claimId(), response.vector(), clock.instant());
        embeddings.saveAndFlush(embedding); return true;
    }

    @Transactional
    boolean fail(WorkClaim work, String code) {
        CandidateEmbedding embedding = embeddings.lockById(work.embeddingId()).orElse(null);
        if (embedding == null || !embedding.belongsTo(work.claimId())) return false;
        embedding.fail(work.claimId(), code, clock.instant()); embeddings.saveAndFlush(embedding); return true;
    }

    private static boolean matches(WorkClaim work, AiEmbeddingResponse response) {
        return work.provider().equals(response.identity().provider()) && work.model().equals(response.identity().model())
                && work.modelRevision().equals(response.modelRevision()) && work.dimensions() == response.dimensions()
                && response.vector().length == work.dimensions();
    }

    record WorkClaim(UUID embeddingId, UUID profileId, UUID analysisId, long sourceRevision,
            String provider, String model, String modelRevision, int dimensions, byte[] inputHash, UUID claimId) {
        WorkClaim { inputHash = Arrays.copyOf(inputHash, inputHash.length); }
        @Override public byte[] inputHash() { return Arrays.copyOf(inputHash, inputHash.length); }
    }
}
