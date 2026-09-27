package com.recruitai.candidate;

import com.recruitai.candidate.entity.CandidateProfile;
import com.recruitai.candidate.repository.CandidateProfileRepository;
import com.recruitai.candidate.service.CandidateProfileInitializer;
import com.recruitai.user.api.UserCreated;
import com.recruitai.user.api.UserRole;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CandidateProfileInitializerTest {
    private final CandidateProfileRepository profiles = mock(CandidateProfileRepository.class);
    private final CandidateProfileInitializer initializer = new CandidateProfileInitializer(profiles);

    @Test
    void createsPrivateProfileForNewCandidate() {
        UUID userId = UUID.randomUUID();
        Instant occurredAt = Instant.parse("2026-09-24T00:00:00Z");
        when(profiles.findByUserId(userId)).thenReturn(Optional.empty());

        initializer.initialize(new UserCreated(userId, UserRole.CANDIDATE, occurredAt));

        ArgumentCaptor<CandidateProfile> profile = ArgumentCaptor.forClass(CandidateProfile.class);
        verify(profiles).save(profile.capture());
        assertThat(profile.getValue().userId()).isEqualTo(userId);
        assertThat(profile.getValue().profileVisibility().name()).isEqualTo("PRIVATE");
        assertThat(profile.getValue().updatedAt()).isEqualTo(occurredAt);
    }

    @Test
    void ignoresNonCandidates() {
        initializer.initialize(new UserCreated(UUID.randomUUID(), UserRole.RECRUITER, Instant.now()));
        verifyNoInteractions(profiles);
    }
}
