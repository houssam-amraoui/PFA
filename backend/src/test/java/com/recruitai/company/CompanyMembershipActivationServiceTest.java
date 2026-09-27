package com.recruitai.company;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.entity.Company;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.company.service.CompanyMembershipService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyMembershipActivationServiceTest {
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final UserAccountService users = mock(UserAccountService.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final UUID companyId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-09-24T00:00:00Z");
    private final CompanyMembershipService service = new CompanyMembershipService(memberships, users,
            companies, Clock.fixed(now, ZoneOffset.UTC));

    @BeforeEach
    void setupActorAndLock() {
        when(users.findById(actorId)).thenReturn(Optional.of(account(actorId, UserRole.COMPANY_ADMIN, true)));
        when(memberships.findByCompanyIdAndUserId(companyId, actorId)).thenReturn(Optional.of(
                new CompanyMembership(actorId, companyId, MembershipRole.COMPANY_ADMIN, now.minusSeconds(60))));
        when(companies.lockById(companyId)).thenReturn(Optional.of(
                new Company("Atlas", null, null, null, null, null, now.minusSeconds(60))));
        when(memberships.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void deactivatesRecruiterWithExpectedVersion() {
        UUID memberId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        CompanyMembership recruiter = new CompanyMembership(recruiterId, companyId,
                MembershipRole.RECRUITER, now.minusSeconds(30));
        when(memberships.lockByIdAndCompanyId(memberId, companyId)).thenReturn(Optional.of(recruiter));
        when(users.findById(recruiterId)).thenReturn(Optional.of(account(recruiterId, UserRole.RECRUITER, true)));
        when(memberships.countActiveEnabledAdministrators(companyId)).thenReturn(1L);

        var result = service.updateActive(companyId, memberId, actorId, "COMPANY_ADMIN", false, 0);

        assertThat(result.active()).isFalse();
        verify(memberships).saveAndFlush(recruiter);
    }

    @Test
    void preservesLastActiveEnabledCompanyAdministrator() {
        UUID memberId = UUID.randomUUID();
        CompanyMembership admin = new CompanyMembership(actorId, companyId,
                MembershipRole.COMPANY_ADMIN, now.minusSeconds(30));
        when(memberships.lockByIdAndCompanyId(memberId, companyId)).thenReturn(Optional.of(admin));
        when(memberships.countActiveEnabledAdministrators(companyId)).thenReturn(1L);

        assertThatThrownBy(() -> service.updateActive(companyId, memberId, actorId,
                "COMPANY_ADMIN", false, 0)).isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("LAST_COMPANY_ADMIN"));
        verify(memberships, never()).saveAndFlush(admin);
    }

    @Test
    void doesNotActivateGloballyDisabledUser() {
        UUID memberId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        CompanyMembership recruiter = new CompanyMembership(recruiterId, companyId,
                MembershipRole.RECRUITER, now.minusSeconds(30));
        recruiter.changeActive(false, now.minusSeconds(10));
        when(memberships.lockByIdAndCompanyId(memberId, companyId)).thenReturn(Optional.of(recruiter));
        when(users.findById(recruiterId)).thenReturn(Optional.of(account(recruiterId, UserRole.RECRUITER, false)));

        assertThatThrownBy(() -> service.updateActive(companyId, memberId, actorId,
                "COMPANY_ADMIN", true, 0)).isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("STATE_CONFLICT"));
        verify(memberships, never()).saveAndFlush(recruiter);
    }

    @Test
    void rejectsStaleMembershipVersion() {
        UUID memberId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        CompanyMembership recruiter = new CompanyMembership(recruiterId, companyId,
                MembershipRole.RECRUITER, now.minusSeconds(30));
        when(memberships.lockByIdAndCompanyId(memberId, companyId)).thenReturn(Optional.of(recruiter));
        when(users.findById(recruiterId)).thenReturn(Optional.of(account(recruiterId, UserRole.RECRUITER, true)));

        assertThatThrownBy(() -> service.updateActive(companyId, memberId, actorId,
                "COMPANY_ADMIN", false, 9)).isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("VERSION_CONFLICT"));
    }

    private UserAccount account(UUID id, UserRole role, boolean enabled) {
        return new UserAccount(id, "Test", "User", id + "@example.com", "hash",
                role, enabled, now, 0, 0);
    }
}
