package com.recruitai.company;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.company.dto.CompanyDtos.CompanyView;
import com.recruitai.company.dto.CompanyDtos.CreateCompanyRequest;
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
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyCreationServiceTest {
    CompanyRepository companies = mock(CompanyRepository.class);
    CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    UserAccountService users = mock(UserAccountService.class);
    UUID userId = UUID.randomUUID();
    Instant now = Instant.parse("2026-09-24T00:00:00Z");
    CompanyService service;

    @BeforeEach
    void setup() {
        Clock clock = Clock.fixed(now, ZoneOffset.UTC);
        service = new CompanyService(companies, memberships,
                new CompanyMembershipService(memberships, users, companies, clock),
                users, new CompanyInputValidator(), clock);
        when(users.findById(userId)).thenReturn(Optional.of(account(UserRole.COMPANY_ADMIN, true)));
        when(companies.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(memberships.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createsPendingCompanyAndActiveFounderMembershipAtomically() {
        CreateCompanyRequest request = new CreateCompanyRequest(" Atlas Technologies ",
                " Company description ", " Technology ", "https://example.com",
                " Casablanca ", "MA");

        CompanyView result = service.create(userId, "COMPANY_ADMIN", request);

        assertThat(result.name()).isEqualTo("Atlas Technologies");
        assertThat(result.verificationStatus()).isEqualTo(VerificationStatus.PENDING);
        assertThat(result.capabilities().canEdit()).isTrue();
        assertThat(result.capabilities().canManageMembers()).isTrue();
        assertThat(result.capabilities().canPublish()).isFalse();
        ArgumentCaptor<CompanyMembership> membership = ArgumentCaptor.forClass(CompanyMembership.class);
        verify(memberships).saveAndFlush(membership.capture());
        assertThat(membership.getValue().userId()).isEqualTo(userId);
        assertThat(membership.getValue().companyId()).isEqualTo(result.id());
        assertThat(membership.getValue().membershipRole()).isEqualTo(MembershipRole.COMPANY_ADMIN);
        assertThat(membership.getValue().active()).isTrue();
    }

    @Test
    void rejectsExistingMembershipBeforeCreatingCompany() {
        when(memberships.existsByUserId(userId)).thenReturn(true);

        assertThatThrownBy(() -> service.create(userId, "COMPANY_ADMIN", validRequest()))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("MEMBERSHIP_EXISTS"));
        verify(companies, never()).saveAndFlush(any());
    }

    @Test
    void rejectsDisabledOrNonAdminUsersAtServiceBoundary() {
        when(users.findById(userId)).thenReturn(Optional.of(account(UserRole.RECRUITER, true)));
        assertThatThrownBy(() -> service.create(userId, "RECRUITER", validRequest()))
                .isInstanceOf(AccessDeniedException.class);
        when(users.findById(userId)).thenReturn(Optional.of(account(UserRole.COMPANY_ADMIN, false)));
        assertThatThrownBy(() -> service.create(userId, "COMPANY_ADMIN", validRequest()))
                .isInstanceOf(AccessDeniedException.class);
        verify(companies, never()).saveAndFlush(any());
    }

    @Test
    void rejectsInvalidWebsiteAndCityWithoutCountryBeforePersistence() {
        assertThatThrownBy(() -> service.create(userId, "COMPANY_ADMIN",
                new CreateCompanyRequest("Atlas", null, null, "file:///secret", "Casablanca", null)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("VALIDATION_ERROR"));
        verify(companies, never()).saveAndFlush(any());
    }

    private CreateCompanyRequest validRequest() {
        return new CreateCompanyRequest("Atlas", null, null, null, null, null);
    }

    private UserAccount account(UserRole role, boolean enabled) {
        return new UserAccount(userId, "Sara", "Admin", "sara@example.com", "hash",
                role, enabled, now, 0, 0);
    }
}
