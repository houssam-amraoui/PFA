package com.recruitai.matching.service;

import com.recruitai.ai.api.*;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.cv.api.CandidateAnalysisAdopted;
import com.recruitai.matching.config.EmbeddingProperties;
import com.recruitai.matching.entity.CandidateEmbedding;
import com.recruitai.matching.entity.EmbeddingStatus;
import com.recruitai.matching.repository.CandidateEmbeddingRepository;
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
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CandidateEmbeddingStateServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-24T12:00:00Z");
    @Mock CandidateEmbeddingRepository repository;
    @Mock CandidateAnalysisProfileAccess profiles;
    @Mock CandidateEmbeddingInput inputs;
    @Mock AiEmbeddingProvider provider;
    private CandidateEmbeddingStateService service;
    private UUID profileId;
    private UUID analysisId;

    @BeforeEach
    void setUp() {
        service = new CandidateEmbeddingStateService(repository, profiles, inputs, provider,
                new EmbeddingProperties(), Clock.fixed(NOW, ZoneOffset.UTC));
        profileId = UUID.randomUUID(); analysisId = UUID.randomUUID();
    }

    @Test
    void preparesPendingTargetWithConfiguredIdentityAndHash() {
        var source = source();
        byte[] hash = new byte[32]; hash[0] = 7;
        when(profiles.requireEmbeddingSource(profileId, analysisId, 3)).thenReturn(source);
        when(inputs.render(source)).thenReturn(new CandidateEmbeddingInput.Input("input", hash));
        when(provider.target()).thenReturn(new AiEmbeddingTarget(
                new AiProviderIdentity("openai", "embed"), "configured", 3));
        when(repository.lockByProfileId(profileId)).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(CandidateEmbedding.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Optional<UUID> result = service.prepare(new CandidateAnalysisAdopted(profileId, analysisId, 3, NOW));

        assertThat(result).isPresent();
    }

    @Test
    void completionRequiresClaimCurrentSourceAndMatchingProviderIdentity() {
        byte[] hash = new byte[32]; hash[0] = 1;
        CandidateEmbedding embedding = new CandidateEmbedding(profileId, analysisId, 3,
                "openai", "embed", "configured", 3, hash, NOW.minusSeconds(10));
        UUID claim = UUID.randomUUID(); embedding.start(claim, NOW.minusSeconds(5), NOW.plusSeconds(60));
        var work = new CandidateEmbeddingStateService.WorkClaim(embedding.id(), profileId, analysisId, 3,
                "openai", "embed", "configured", 3, hash, claim);
        when(profiles.lockEmbeddingSource(profileId, analysisId, 3)).thenReturn(source());
        when(repository.lockById(embedding.id())).thenReturn(Optional.of(embedding));

        boolean completed = service.complete(work, new AiEmbeddingResponse(new float[]{1, 2, 3},
                new AiProviderIdentity("openai", "embed"), "configured", 3));

        assertThat(completed).isTrue();
        assertThat(embedding.status()).isEqualTo(EmbeddingStatus.READY);
        assertThat(embedding.embedding()).containsExactly(1, 2, 3);
    }

    @Test
    void reconciliationRecreatesEmbeddingWhenConfiguredModelChanges() {
        byte[] oldHash = new byte[32]; oldHash[0] = 1;
        byte[] newHash = new byte[32]; newHash[0] = 2;
        CandidateEmbedding embedding = new CandidateEmbedding(profileId, analysisId, 3,
                "openai", "old-model", "old-revision", 3, oldHash, NOW.minusSeconds(10));
        UUID claim = UUID.randomUUID(); embedding.start(claim, NOW.minusSeconds(5), NOW.plusSeconds(60));
        embedding.complete(claim, new float[]{1, 2, 3}, NOW.minusSeconds(1));
        when(repository.findById(embedding.id())).thenReturn(Optional.of(embedding));
        when(profiles.findEmbeddingSource(profileId)).thenReturn(Optional.of(source()));
        when(inputs.render(source())).thenReturn(new CandidateEmbeddingInput.Input("new input", newHash));
        when(provider.target()).thenReturn(new AiEmbeddingTarget(
                new AiProviderIdentity("openai", "new-model"), "new-revision", 4));
        when(repository.lockByProfileId(profileId)).thenReturn(Optional.of(embedding));
        when(repository.saveAndFlush(embedding)).thenReturn(embedding);

        assertThat(service.reconcile(embedding.id())).contains(embedding.id());
        assertThat(embedding.status()).isEqualTo(EmbeddingStatus.PENDING);
        assertThat(embedding.model()).isEqualTo("new-model");
        assertThat(embedding.dimensions()).isEqualTo(4);
        assertThat(embedding.embedding()).isNull();
    }

    private CandidateAnalysisProfileAccess.EmbeddingSource source() {
        return new CandidateAnalysisProfileAccess.EmbeddingSource(profileId, analysisId, 3,
                new CandidateAnalysisProfileAccess.ProfessionalData("Engineer", "Summary", null, null,
                        List.of(), List.of(), List.of(), List.of(), List.of()));
    }
}
