package com.recruitai.company.api;

import java.util.Optional;
import java.util.UUID;

public interface CompanyMembershipReader {
    Optional<CompanyMembershipSnapshot> findByUserId(UUID userId);
    Optional<CompanyMemberActor> findActor(UUID companyId, UUID userId);

    record CompanyMemberActor(UUID userId, String displayName, MembershipRole role) {}
}
