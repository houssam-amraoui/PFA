package com.recruitai.company.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.dto.CompanyDtos.CompanyCapabilities;
import com.recruitai.company.dto.CompanyDtos.CompanyResponse;
import com.recruitai.company.dto.CompanyDtos.CompanyView;
import com.recruitai.company.dto.CompanyDtos.CreateCompanyRequest;
import com.recruitai.company.dto.CompanyDtos.PublicCompany;
import com.recruitai.company.dto.CompanyDtos.UpdateCompanyRequest;
import com.recruitai.company.entity.Company;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.user.api.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyService {
    private final CompanyRepository companies;
    private final CompanyMembershipRepository memberships;
    private final CompanyMembershipService membershipService;
    private final UserAccountService users;
    private final CompanyInputValidator validator;
    private final Clock clock;

    public CompanyService(CompanyRepository companies, CompanyMembershipRepository memberships,
            CompanyMembershipService membershipService, UserAccountService users,
            CompanyInputValidator validator, Clock clock) {
        this.companies = companies;
        this.memberships = memberships;
        this.membershipService = membershipService;
        this.users = users;
        this.validator = validator;
        this.clock = clock;
    }

    @Transactional
    public CompanyView create(UUID userId, String authenticatedRole, CreateCompanyRequest request) {
        UserAccount founder = authorizeCompanyAdmin(userId, authenticatedRole);
        if (memberships.existsByUserId(userId)) {
            throw membershipExists();
        }
        validator.validate(request);
        Instant now = clock.instant();
        Company company = new Company(CompanyInputValidator.required(request.name()),
                CompanyInputValidator.optional(request.description()),
                CompanyInputValidator.optional(request.industry()),
                CompanyInputValidator.optional(request.website()),
                CompanyInputValidator.optional(request.city()),
                CompanyInputValidator.optional(request.country()), now);
        companies.saveAndFlush(company);
        CompanyMembership membership = membershipService.createAssociation(founder, company.id(),
                MembershipRole.COMPANY_ADMIN, now);
        return toView(company, membership);
    }

    @Transactional(readOnly = true)
    public CompanyResponse get(UUID companyId, UUID userId, String authenticatedRole) {
        Company company = companies.findById(companyId).orElseThrow(CompanyService::notFound);
        if (userId != null && authenticatedRole != null) {
            UserAccount user = users.findById(userId).filter(UserAccount::enabled).orElse(null);
            CompanyMembership membership = memberships.findByCompanyIdAndUserId(companyId, userId)
                    .filter(CompanyMembership::active).orElse(null);
            if (user != null && membership != null && roleMatches(user, membership, authenticatedRole)) {
                return toView(company, membership);
            }
        }
        if (company.verificationStatus() == com.recruitai.company.api.VerificationStatus.VERIFIED) {
            return toPublic(company);
        }
        throw notFound();
    }

    @Transactional
    public CompanyView update(UUID companyId, UUID userId, String authenticatedRole,
            UpdateCompanyRequest request) {
        UserAccount user = authorizeCompanyAdmin(userId, authenticatedRole);
        CompanyMembership membership = memberships.findByCompanyIdAndUserId(companyId, userId)
                .filter(CompanyMembership::active)
                .filter(value -> value.membershipRole() == MembershipRole.COMPANY_ADMIN)
                .orElseThrow(CompanyService::notFound);
        if (!roleMatches(user, membership, authenticatedRole)) {
            throw new AccessDeniedException("Company administrator membership required");
        }
        validator.validate(request);
        Company company = companies.findById(companyId).orElseThrow(CompanyService::notFound);
        if (company.version() != request.version()) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                    "The company changed. Refresh before retrying.");
        }
        company.updateProfile(CompanyInputValidator.required(request.name()),
                CompanyInputValidator.optional(request.description()),
                CompanyInputValidator.optional(request.industry()),
                CompanyInputValidator.optional(request.website()),
                CompanyInputValidator.optional(request.city()),
                CompanyInputValidator.optional(request.country()), clock.instant());
        companies.saveAndFlush(company);
        return toView(company, membership);
    }

    private UserAccount authorizeCompanyAdmin(UUID userId, String authenticatedRole) {
        UserAccount user = users.findById(userId)
                .orElseThrow(() -> new AccessDeniedException("Account unavailable"));
        if (!user.enabled() || user.role() != UserRole.COMPANY_ADMIN
                || !UserRole.COMPANY_ADMIN.name().equals(authenticatedRole)) {
            throw new AccessDeniedException("Company administrator access required");
        }
        return user;
    }

    private static CompanyView toView(Company company, CompanyMembership membership) {
        boolean activeAdmin = membership.active()
                && membership.membershipRole() == MembershipRole.COMPANY_ADMIN;
        boolean canPublish = membership.active()
                && company.verificationStatus() == com.recruitai.company.api.VerificationStatus.VERIFIED;
        return new CompanyView(company.id(), company.name(), company.description(), company.industry(),
                company.website(), company.city(), company.country(), null, company.version(),
                company.verificationStatus(), company.verificationReason(), company.createdAt(),
                company.updatedAt(), new CompanyCapabilities(activeAdmin, activeAdmin, canPublish));
    }

    private static PublicCompany toPublic(Company company) {
        return new PublicCompany(company.id(), company.name(), company.description(), company.industry(),
                company.website(), company.city(), company.country(), null);
    }

    private static boolean roleMatches(UserAccount user, CompanyMembership membership, String authenticatedRole) {
        if (!user.role().name().equals(authenticatedRole)) return false;
        return switch (membership.membershipRole()) {
            case RECRUITER -> user.role() == UserRole.RECRUITER;
            case COMPANY_ADMIN -> user.role() == UserRole.COMPANY_ADMIN;
        };
    }

    private static ApiException membershipExists() {
        return CompanyMembershipService.membershipExists();
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Company was not found.");
    }
}
