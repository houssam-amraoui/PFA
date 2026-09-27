package com.recruitai.auth;

import com.recruitai.auth.entity.AuthSession;
import com.recruitai.auth.repository.AuthSessionRepository;
import com.recruitai.auth.repository.RefreshTokenRepository;
import com.recruitai.auth.service.UserEnabledChangedListener;
import com.recruitai.user.api.UserEnabledChanged;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserEnabledChangedListenerTest {
    @Mock AuthSessionRepository sessions;
    @Mock RefreshTokenRepository refreshTokens;

    @Test
    void disablingRevokesEverySessionFamilyAndRefreshToken() {
        UUID userId = UUID.randomUUID();
        Instant now = Instant.parse("2026-09-26T10:00:00Z");
        AuthSession session = new AuthSession(userId, now.minus(1, ChronoUnit.HOURS),
                now.plus(1, ChronoUnit.DAYS));
        when(sessions.findByUserId(userId)).thenReturn(List.of(session));
        var listener = new UserEnabledChangedListener(sessions, refreshTokens);

        listener.on(new UserEnabledChanged(userId, false, now));

        assertThat(session.activeAt(now)).isFalse();
        verify(refreshTokens).revokeForSession(session.id(), now);
    }
}
