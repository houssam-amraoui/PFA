package com.recruitai.company.service;

import com.recruitai.company.api.CompanyDirectory;
import com.recruitai.company.api.CompanySummary;
import com.recruitai.company.entity.Company;
import com.recruitai.company.repository.CompanyRepository;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyDirectoryService implements CompanyDirectory {
    private final CompanyRepository companies;

    public CompanyDirectoryService(CompanyRepository companies) {
        this.companies = companies;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CompanySummary> findById(UUID companyId) {
        return companies.findById(companyId).map(CompanyDirectoryService::summary);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, CompanySummary> findByIds(Collection<UUID> companyIds) {
        return companies.findAllById(companyIds).stream()
                .map(CompanyDirectoryService::summary)
                .collect(Collectors.toUnmodifiableMap(CompanySummary::id, Function.identity()));
    }

    @Override
    @Transactional
    public Optional<CompanySummary> lockById(UUID companyId) {
        return companies.lockById(companyId).map(CompanyDirectoryService::summary);
    }

    private static CompanySummary summary(Company company) {
        return new CompanySummary(company.id(), company.name(), null, company.verificationStatus());
    }
}
