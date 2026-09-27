package com.recruitai.company;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.company.dto.CompanyDtos.CompanyView;
import com.recruitai.company.dto.CompanyDtos.PublicCompany;
import com.recruitai.company.dto.CompanyDtos.UpdateCompanyRequest;
import com.recruitai.company.entity.Company;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.company.service.CompanyInputValidator;
import com.recruitai.company.service.CompanyMembershipService;
import com.recruitai.company.service.CompanyService;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.user.api.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyReadUpdateServiceTest {
    CompanyRepository companies = mock(CompanyRepository.class);
    CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    UserAccountService users = mock(UserAccountService.class);
    UUID companyId = UUID.randomUUID();
    UUID userId = UUID.randomUUID();
    Instant now = Instant.parse("2026-09-24T00:00:00Z");
    CompanyService service;

    @BeforeEach
    void setup() {
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);
        service = new CompanyService(companies, memberships,
                new CompanyMembershipService(memberships, users, companies, clock),
                users, new CompanyInputValidator(), clock);
    }

    @Test
    void exposesOnlyVerifiedCompaniesToThePublic() {
        Company verified = mock(Company.class);
        when(verified.id()).thenReturn(companyId);
        when(verified.name()).thenReturn("Atlas");
        when(verified.verificationStatus()).thenReturn(VerificationStatus.VERIFIED);
        when(companies.findById(companyId)).thenReturn(Optional.of(verified));

        assertThat(service.get(companyId, null, null))
                .isInstanceOfSatisfying(PublicCompany.class,
                        result -> assertThat(result.name()).isEqualTo("Atlas"));

        Company pending = new Company("Pending", null, null, null, null, null, now);
        when(companies.findById(companyId)).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> service.get(companyId, null, null))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("NOT_FOUND"));
    }

    @Test
    void activeRecruiterCanReadOwnPendingCompanyWithoutEditCapabilities() {
        Company company = new Company("Atlas", null, null, null, null, null, now);
        CompanyMembership membership = new CompanyMembership(userId, company.id(), MembershipRole.RECRUITER, now);
        when(companies.findById(company.id())).thenReturn(Optional.of(company));
        when(users.findById(userId)).thenReturn(Optional.of(account(UserRole.RECRUITER, true)));
        when(memberships.findByCompanyIdAndUserId(company.id(), userId)).thenReturn(Optional.of(membership));

        assertThat(service.get(company.id(), userId, "RECRUITER"))
                .isInstanceOfSatisfying(CompanyView.class, result -> {
                    assertThat(result.verificationStatus()).isEqualTo(VerificationStatus.PENDING);
                    assertThat(result.capabilities().canEdit()).isFalse();
                    assertThat(result.capabilities().canManageMembers()).isFalse();
                    assertThat(result.capabilities().canPublish()).isFalse();
                });
    }

    @Test
    void activeCompanyAdminCanUpdateProfileWithoutChangingVerification() {
        Company company = new Company("Old name", null, null, null, null, null, now.minusSeconds(60));
        CompanyMembership membership = new CompanyMembership(userId, company.id(), MembershipRole.COMPANY_ADMIN, now);
        when(users.findById(userId)).thenReturn(Optional.of(account(UserRole.COMPANY_ADMIN, true)));
        when(memberships.findByCompanyIdAndUserId(company.id(), userId)).thenReturn(Optional.of(membership));
        when(companies.findById(company.id())).thenReturn(Optional.of(company));
        when(companies.saveAndFlush(company)).thenReturn(company);

        CompanyView result = service.update(company.id(), userId, "COMPANY_ADMIN",
                new UpdateCompanyRequest(" New name ", " Description ", " Technology ",
                        "https://example.com", "Casablanca", "MA", 0));

        assertThat(result.name()).isEqualTo("New name");
        assertThat(result.description()).isEqualTo("Description");
        assertThat(result.verificationStatus()).isEqualTo(VerificationStatus.PENDING);
        assertThat(result.updatedAt()).isEqualTo(now);
        verify(companies).saveAndFlush(company);
    }

    @Test
    void rejectsWrongRoleWrongCompanyAndStaleVersion() {
        when(users.findById(userId)).thenReturn(Optional.of(account(UserRole.RECRUITER, true)));
        assertThatThrownBy(() -> service.update(companyId, userId, "RECRUITER", update(0)))
                .isInstanceOf(AccessDeniedException.class);

        when(users.findById(userId)).thenReturn(Optional.of(account(UserRole.COMPANY_ADMIN, true)));
        when(memberships.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.update(companyId, userId, "COMPANY_ADMIN", update(0)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("NOT_FOUND"));

        Company company = new Company("Atlas", null, null, null, null, null, now);
        CompanyMembership membership = new CompanyMembership(userId, company.id(), MembershipRole.COMPANY_ADMIN, now);
        when(memberships.findByCompanyIdAndUserId(company.id(), userId)).thenReturn(Optional.of(membership));
        when(companies.findById(company.id())).thenReturn(Optional.of(company));
        assertThatThrownBy(() -> service.update(company.id(), userId, "COMPANY_ADMIN", update(4)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("VERSION_CONFLICT"));
        verify(companies, never()).saveAndFlush(any());
    }

    private UpdateCompanyRequest update(long version) {
        return new UpdateCompanyRequest("Atlas", null, null, null, null, null, version);
    }

    private UserAccount account(UserRole role, boolean enabled) {
        return new UserAccount(userId, "Sara", "Admin", "sara@example.com", "hash",
                role, enabled, now, 0, 0);
    }
}
