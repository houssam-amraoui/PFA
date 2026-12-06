package com.recruitai.company;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.dto.CompanyDtos.PageResponse;
import com.recruitai.company.dto.CompanyDtos.MemberView;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyMembershipRepository.MemberRow;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.company.service.CompanyMembershipService;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.user.api.UserRole;
import java.time.Instant;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyMemberListingServiceTest {
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final UserAccountService users = mock(UserAccountService.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final CompanyMembershipService service = new CompanyMembershipService(memberships, users,
            companies, Clock.fixed(Instant.parse("2026-09-24T00:00:00Z"), ZoneOffset.UTC));
    private final UUID companyId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-09-24T00:00:00Z");

    @BeforeEach
    void authorizeActor() {
        when(users.findById(actorId)).thenReturn(Optional.of(account(actorId, UserRole.COMPANY_ADMIN, true)));
        when(memberships.findByCompanyIdAndUserId(companyId, actorId)).thenReturn(Optional.of(
                new CompanyMembership(actorId, companyId, MembershipRole.COMPANY_ADMIN, now)));
        when(memberships.countActiveEnabledAdministrators(companyId)).thenReturn(1L);
    }

    @Test
    void listsScopedFilteredMembersWithContractPagination() {
        MemberRow row = row(MembershipRole.RECRUITER, true, true);
        PageRequest request = PageRequest.of(1, 2);
        when(memberships.findMemberRows(eq(companyId), eq("%rita!%%"), eq(true),
                eq("RECRUITER"), eq("lastName"), eq("asc"), eq(request)))
                .thenReturn(new PageImpl<>(List.of(row), request, 3));

        PageResponse<MemberView> result = service.list(companyId, actorId, "COMPANY_ADMIN",
                " Rita% ", true, MembershipRole.RECRUITER, "lastName,asc", 1, 2);

        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(2);
        assertThat(result.totalElements()).isEqualTo(3);
        assertThat(result.totalPages()).isEqualTo(2);
        assertThat(result.items()).singleElement().satisfies(member -> {
            assertThat(member.user().email()).isEqualTo("rita@example.com");
            assertThat(member.role()).isEqualTo(MembershipRole.RECRUITER);
            assertThat(member.canChangeActive()).isTrue();
        });
    }

    @Test
    void rejectsUnsupportedSortBeforeQueryingRows() {
        assertThatThrownBy(() -> service.list(companyId, actorId, "COMPANY_ADMIN",
                null, null, null, "email,asc", 0, 20))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("VALIDATION_ERROR"));
    }

    @Test
    void rejectsCrossCompanyOrInactiveAdministrator() {
        when(memberships.findByCompanyIdAndUserId(companyId, actorId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.list(companyId, actorId, "COMPANY_ADMIN",
                null, null, null, null, 0, 20)).isInstanceOf(ApiException.class);
        CompanyMembership inactive = inactiveMembership(actorId);
        when(memberships.findByCompanyIdAndUserId(companyId, actorId)).thenReturn(Optional.of(inactive));
        assertThatThrownBy(() -> service.list(companyId, actorId, "COMPANY_ADMIN",
                null, null, null, null, 0, 20)).isInstanceOf(ApiException.class);
    }

    private CompanyMembership inactiveMembership(UUID userId) {
        CompanyMembership membership = mock(CompanyMembership.class);
        when(membership.active()).thenReturn(false);
        return membership;
    }

    private UserAccount account(UUID id, UserRole role, boolean enabled) {
        return new UserAccount(id, "Sara", "Admin", "sara@example.com", "hash",
                role, enabled, now, 0, 0);
    }

    private MemberRow row(MembershipRole role, boolean active, boolean enabled) {
        MemberRow row = mock(MemberRow.class);
        when(row.getMemberId()).thenReturn(UUID.randomUUID().toString());
        when(row.getCompanyId()).thenReturn(companyId.toString());
        when(row.getUserId()).thenReturn(UUID.randomUUID().toString());
        when(row.getFirstName()).thenReturn("Rita");
        when(row.getLastName()).thenReturn("Recruiter");
        when(row.getEmail()).thenReturn("rita@example.com");
        when(row.getUserRole()).thenReturn(role.name());
        when(row.getUserEnabled()).thenReturn(enabled);
        when(row.getEmailVerifiedAt()).thenReturn(now);
        when(row.getMembershipRole()).thenReturn(role.name());
        when(row.getActive()).thenReturn(active);
        when(row.getCreatedAt()).thenReturn(now);
        return row;
    }
}
