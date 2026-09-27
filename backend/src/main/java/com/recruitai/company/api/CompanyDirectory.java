package com.recruitai.company.api;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface CompanyDirectory {
    Optional<CompanySummary> findById(UUID companyId);
    Map<UUID, CompanySummary> findByIds(Collection<UUID> companyIds);
    Optional<CompanySummary> lockById(UUID companyId);
}
