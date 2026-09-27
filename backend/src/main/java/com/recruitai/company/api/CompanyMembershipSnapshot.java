package com.recruitai.company.api;

import java.util.UUID;

public record CompanyMembershipSnapshot(UUID id, UUID companyId, MembershipRole role,
                                        boolean active, VerificationStatus verificationStatus) {}
