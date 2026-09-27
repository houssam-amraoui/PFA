package com.recruitai.application.api;

import java.util.UUID;

public interface ApplicationCvAccess {
    boolean isCvRetained(UUID cvId);
    boolean canCompanyMemberDownload(UUID userId, UUID applicationId, UUID cvId);
}
