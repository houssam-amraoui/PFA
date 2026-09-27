package com.recruitai.company.service;

import java.time.Instant;
import java.util.UUID;

public interface CompanyInvitationDelivery {
    void deliver(UUID invitationId, String email, String rawToken, Instant expiresAt);
}
