package com.recruitai.company;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.InvitationStatus;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.config.CompanyProperties;
import com.recruitai.company.entity.Company;
import com.recruitai.company.entity.CompanyInvitation;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyInvitationRepository;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.company.service.CompanyInvitationDelivery;
import com.recruitai.company.service.CompanyInvitationService;
import com.recruitai.company.service.CompanyInvitationIssuer;
import com.recruitai.company.service.CompanyMembershipService;
import com.recruitai.company.service.InvitationSecrets;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.user.api.UserRole;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyInvitationServiceTest {
    private final CompanyInvitationRepository invitations = mock(CompanyInvitationRepository.class);
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final CompanyMembershipService membershipService = mock(CompanyMembershipService.class);
    private final UserAccountService users = mock(UserAccountService.class);
    private final InvitationSecrets secrets = new InvitationSecrets();
    private final CompanyInvitationDelivery delivery = mock(CompanyInvitationDelivery.class);
    private final UUID companyId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-09-24T00:00:00Z");
    private CompanyInvitationService service;

    @BeforeEach
    void setup() {
        service = new CompanyInvitationService(invitations, memberships, companies, membershipService,
                users, secrets, delivery, new CompanyProperties(Duration.ofDays(7)),
                Clock.fixed(now, ZoneOffset.UTC),
                new CompanyInvitationIssuer(invitations, memberships, users));
        when(users.findById(actorId)).thenReturn(Optional.of(account(actorId, "admin@example.com",
                UserRole.COMPANY_ADMIN, true)));
        when(memberships.findByCompanyIdAndUserId(companyId, actorId)).thenReturn(Optional.of(
                new CompanyMembership(actorId, companyId, MembershipRole.COMPANY_ADMIN, now)));
        when(invitations.lockByEmailAndStatus(any(), eq(InvitationStatus.PENDING))).thenReturn(List.of());
        when(invitations.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void createsPendingInvitationAndDeliversAnOpaqueToken() {
        var result = service.invite(companyId, actorId, "COMPANY_ADMIN", " Recruiter@Example.COM ");

        assertThat(result.email()).isEqualTo("recruiter@example.com");
        assertThat(result.status()).isEqualTo(InvitationStatus.PENDING);
        assertThat(result.expiresAt()).isEqualTo(now.plus(Duration.ofDays(7)));
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(delivery).deliver(eq(result.id()), eq("recruiter@example.com"), token.capture(),
                eq(result.expiresAt()));
        assertThat(token.getValue()).isNotBlank().doesNotContain("=");
    }

    @Test
    void reportsPendingAndExistingMembershipConflictsWithoutIssuingAnotherInvitation() {
        CompanyInvitation pending = new CompanyInvitation(companyId, "recruiter@example.com",
                secrets.hash("pending-token"), actorId, now.minusSeconds(10), now.plusSeconds(60));
        when(invitations.lockByEmailAndStatus("recruiter@example.com", InvitationStatus.PENDING))
                .thenReturn(List.of(pending));
        assertThatThrownBy(() -> service.invite(companyId, actorId, "COMPANY_ADMIN",
                "recruiter@example.com")).isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("INVITATION_PENDING"));

        when(invitations.lockByEmailAndStatus("member@example.com", InvitationStatus.PENDING))
                .thenReturn(List.of());
        UserAccount existing = account(UUID.randomUUID(), "member@example.com", UserRole.RECRUITER, true);
        when(users.findByNormalizedEmail("member@example.com")).thenReturn(Optional.of(existing));
        when(memberships.existsByUserId(existing.id())).thenReturn(true);
        assertThatThrownBy(() -> service.invite(companyId, actorId, "COMPANY_ADMIN",
                "member@example.com")).isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("MEMBERSHIP_EXISTS"));
        verify(delivery, never()).deliver(any(), eq("member@example.com"), any(), any());
    }

    @Test
    void acceptsLiveInvitationForMatchingEnabledRecruiter() {
        String raw = "invitation-token";
        UUID recruiterId = UUID.randomUUID();
        UserAccount recruiter = account(recruiterId, "recruiter@example.com", UserRole.RECRUITER, true);
        CompanyInvitation invitation = new CompanyInvitation(companyId, recruiter.email(), secrets.hash(raw),
                actorId, now.minusSeconds(10), now.plusSeconds(60));
        CompanyMembership membership = new CompanyMembership(recruiterId, companyId,
                MembershipRole.RECRUITER, now);
        Company company = new Company("Atlas", null, null, null, null, null, now);
        when(invitations.lockByTokenHash(any())).thenReturn(Optional.of(invitation));
        when(users.findById(recruiterId)).thenReturn(Optional.of(recruiter));
        when(membershipService.createAssociation(recruiter, companyId, MembershipRole.RECRUITER, now))
                .thenReturn(membership);
        when(companies.findById(companyId)).thenReturn(Optional.of(company));

        var accepted = service.accept(raw, recruiterId);

        assertThat(accepted.id()).isEqualTo(membership.id());
        assertThat(invitation.status()).isEqualTo(InvitationStatus.ACCEPTED);
        verify(users).markEmailVerified(recruiterId, now);
    }

    @Test
    void rejectsWrongEmailGenerically() {
        String raw = "invitation-token";
        UUID recruiterId = UUID.randomUUID();
        CompanyInvitation invitation = new CompanyInvitation(companyId, "invited@example.com", secrets.hash(raw),
                actorId, now.minusSeconds(10), now.plusSeconds(60));
        when(invitations.lockByTokenHash(any())).thenReturn(Optional.of(invitation));
        when(users.findById(recruiterId)).thenReturn(Optional.of(account(recruiterId,
                "different@example.com", UserRole.RECRUITER, true)));

        assertThatThrownBy(() -> service.accept(raw, recruiterId))
                .isInstanceOfSatisfying(ApiException.class,
                        error -> assertThat(error.code()).isEqualTo("INVALID_TOKEN"));
        verify(membershipService, never()).createAssociation(any(), any(), any(), any());
    }

    private UserAccount account(UUID id, String email, UserRole role, boolean enabled) {
        return new UserAccount(id, "Test", "User", email, "hash", role, enabled, now, 0, 0);
    }
}
