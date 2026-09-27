package com.recruitai.company;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.company.service.CompanyMembershipService;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.user.api.UserRole;
import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyMembershipServiceTest {
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final UserAccountService users = mock(UserAccountService.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final CompanyMembershipService service = new CompanyMembershipService(memberships, users,
            companies, Clock.fixed(Instant.parse("2026-09-24T00:00:00Z"), ZoneOffset.UTC));
    private final Instant now = Instant.parse("2026-09-24T00:00:00Z");

    @Test
    void inactiveAssociationStillPreventsJoiningAnotherCompany() {
        UserAccount recruiter = account(UserRole.RECRUITER);
        when(memberships.existsByUserId(recruiter.id())).thenReturn(true);

        assertThatThrownBy(() -> service.createAssociation(
                recruiter, UUID.randomUUID(), MembershipRole.RECRUITER, now))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("MEMBERSHIP_EXISTS"));
        verify(memberships, never()).saveAndFlush(any());
    }

    @Test
    void rejectsAUserRoleThatDoesNotMatchTheMembershipRole() {
        UserAccount admin = account(UserRole.COMPANY_ADMIN);

        assertThatThrownBy(() -> service.createAssociation(
                admin, UUID.randomUUID(), MembershipRole.RECRUITER, now))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("INVITATION_CONFLICT"));
        verify(memberships, never()).saveAndFlush(any());
    }

    @Test
    void translatesConcurrentUniqueUserViolation() {
        UserAccount recruiter = account(UserRole.RECRUITER);
        when(memberships.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.createAssociation(
                recruiter, UUID.randomUUID(), MembershipRole.RECRUITER, now))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("MEMBERSHIP_EXISTS"));
    }

    private UserAccount account(UserRole role) {
        return new UserAccount(UUID.randomUUID(), "Rita", "Recruiter", "rita@example.com",
                "hash", role, true, now, 0, 0);
    }
}
