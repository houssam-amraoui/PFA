package com.recruitai.company.service;

import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanyMembershipSnapshot;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.company.repository.CompanyRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyMembershipQueryService implements CompanyMembershipReader {
    private final CompanyMembershipRepository memberships;
    private final CompanyRepository companies;
    private final UserAccountService users;

    public CompanyMembershipQueryService(CompanyMembershipRepository memberships, CompanyRepository companies,
            UserAccountService users) {
        this.memberships = memberships;
        this.companies = companies;
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CompanyMembershipSnapshot> findByUserId(UUID userId) {
        return memberships.findByUserId(userId).flatMap(this::snapshot);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CompanyMemberActor> findActor(UUID companyId, UUID userId) {
        return memberships.findByCompanyIdAndUserId(companyId, userId).flatMap(membership ->
                users.findById(userId).map(user -> new CompanyMemberActor(userId,
                        user.firstName() + " " + user.lastName(), membership.membershipRole())));
    }

    private Optional<CompanyMembershipSnapshot> snapshot(CompanyMembership membership) {
        return companies.findById(membership.companyId()).map(company -> new CompanyMembershipSnapshot(
                membership.id(), membership.companyId(), membership.membershipRole(), membership.active(),
                company.verificationStatus()));
    }
}
