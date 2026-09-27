package com.recruitai.company.api;

import java.util.UUID;

public interface CompanyInvitationAcceptance {
    InvitationTarget inspect(String rawToken);
    AcceptedMembership accept(String rawToken, UUID userId);

    record InvitationTarget(String email) {}
    record AcceptedMembership(UUID id, UUID companyId, MembershipRole role, boolean active,
            VerificationStatus verificationStatus) {}
}
