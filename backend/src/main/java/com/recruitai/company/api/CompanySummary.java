package com.recruitai.company.api;

import java.util.UUID;

public record CompanySummary(UUID id, String name, String logoUrl,
                             VerificationStatus verificationStatus) {}
