package com.recruitai.company.service;

import com.recruitai.company.api.InvitationStatus;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.entity.CompanyInvitation;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyInvitationRepository;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.user.api.UserRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyInvitationIssuer {
    private final CompanyInvitationRepository invitations;
    private final CompanyMembershipRepository memberships;
    private final UserAccountService users;

    public CompanyInvitationIssuer(CompanyInvitationRepository invitations,
            CompanyMembershipRepository memberships, UserAccountService users) {
        this.invitations = invitations;
        this.memberships = memberships;
        this.users = users;
    }

    @Transactional
    public CompanyInvitation issue(UUID companyId, UUID actorId, String authenticatedRole,
            String normalizedEmail, byte[] tokenHash, Instant now, Instant expiresAt) {
        authorizeAdministrator(companyId, actorId, authenticatedRole);
        List<CompanyInvitation> pending = invitations.lockByEmailAndStatus(
                normalizedEmail, InvitationStatus.PENDING);
        for (CompanyInvitation invitation : pending) invitation.expire(now);
        invitations.flush();
        pending.stream().filter(value -> value.liveAt(now)).findFirst().ifPresent(value -> {
            if (value.companyId().equals(companyId)) throw CompanyInvitationService.invitationPending();
            throw CompanyInvitationService.invitationConflict();
        });
        users.findByNormalizedEmail(normalizedEmail).ifPresent(user -> {
            if (memberships.existsByUserId(user.id())) throw CompanyMembershipService.membershipExists();
            if (!user.enabled() || user.role() != UserRole.RECRUITER) {
                throw CompanyInvitationService.invitationConflict();
            }
        });
        try {
            return invitations.saveAndFlush(new CompanyInvitation(companyId, normalizedEmail,
                    tokenHash, actorId, now, expiresAt));
        } catch (DataIntegrityViolationException exception) {
            throw CompanyInvitationService.invitationPending();
        }
    }

    private void authorizeAdministrator(UUID companyId, UUID actorId, String authenticatedRole) {
        UserAccount actor = users.findById(actorId).filter(UserAccount::enabled)
                .orElseThrow(() -> new AccessDeniedException("Company administrator access required"));
        memberships.findByCompanyIdAndUserId(companyId, actorId)
                .filter(CompanyMembership::active)
                .filter(value -> value.membershipRole() == MembershipRole.COMPANY_ADMIN)
                .orElseThrow(CompanyInvitationService::notFound);
        if (actor.role() != UserRole.COMPANY_ADMIN
                || !UserRole.COMPANY_ADMIN.name().equals(authenticatedRole)) {
            throw new AccessDeniedException("Company administrator access required");
        }
    }
}
