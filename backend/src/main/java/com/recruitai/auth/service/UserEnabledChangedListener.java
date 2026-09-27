package com.recruitai.auth.service;

import com.recruitai.auth.entity.AuthSession;
import com.recruitai.auth.repository.AuthSessionRepository;
import com.recruitai.auth.repository.RefreshTokenRepository;
import com.recruitai.user.api.UserEnabledChanged;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Revokes existing session families before a user-disable transaction commits. */
@Component
public class UserEnabledChangedListener {
    private final AuthSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;

    public UserEnabledChangedListener(AuthSessionRepository sessions,
            RefreshTokenRepository refreshTokens) {
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void on(UserEnabledChanged event) {
        if (event.enabled()) return;
        for (AuthSession session : sessions.findByUserId(event.userId())) {
            session.revoke(event.changedAt(), "ACCOUNT_DISABLED");
            refreshTokens.revokeForSession(session.id(), event.changedAt());
        }
    }
}
