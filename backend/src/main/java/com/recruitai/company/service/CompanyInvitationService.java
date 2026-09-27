package com.recruitai.company.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyInvitationAcceptance;
import com.recruitai.company.api.InvitationStatus;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.config.CompanyProperties;
import com.recruitai.company.dto.CompanyDtos.InvitationView;
import com.recruitai.company.dto.CompanyDtos.PageResponse;
import com.recruitai.company.entity.CompanyInvitation;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.repository.CompanyInvitationRepository;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.user.api.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyInvitationService implements CompanyInvitationAcceptance {
    private final CompanyInvitationRepository invitations;
    private final CompanyMembershipRepository memberships;
    private final CompanyRepository companies;
    private final CompanyMembershipService membershipService;
    private final UserAccountService users;
    private final InvitationSecrets secrets;
    private final CompanyInvitationDelivery delivery;
    private final CompanyProperties properties;
    private final Clock clock;
    private final CompanyInvitationIssuer issuer;

    public CompanyInvitationService(CompanyInvitationRepository invitations,
            CompanyMembershipRepository memberships, CompanyRepository companies,
            CompanyMembershipService membershipService, UserAccountService users,
            InvitationSecrets secrets, CompanyInvitationDelivery delivery,
            CompanyProperties properties, Clock clock, CompanyInvitationIssuer issuer) {
        this.invitations = invitations;
        this.memberships = memberships;
        this.companies = companies;
        this.membershipService = membershipService;
        this.users = users;
        this.secrets = secrets;
        this.delivery = delivery;
        this.properties = properties;
        this.clock = clock;
        this.issuer = issuer;
    }

    public InvitationView invite(UUID companyId, UUID actorId, String authenticatedRole, String email) {
        String normalizedEmail = normalizeEmail(email);
        Instant now = clock.instant();
        String rawToken = secrets.create();
        CompanyInvitation invitation = issuer.issue(companyId, actorId, authenticatedRole,
                normalizedEmail, secrets.hash(rawToken), now, now.plus(properties.invitationLifetime()));
        try {
            delivery.deliver(invitation.id(), normalizedEmail, rawToken, invitation.expiresAt());
        } catch (RuntimeException exception) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                    "Invitation delivery is temporarily unavailable.");
        }
        return toView(invitation);
    }

    @Transactional
    public PageResponse<InvitationView> list(UUID companyId, UUID actorId, String authenticatedRole,
            String q, InvitationStatus status, String sort, int page, int size) {
        authorizeAdministrator(companyId, actorId, authenticatedRole);
        invitations.expirePending(companyId, clock.instant(),
                InvitationStatus.PENDING, InvitationStatus.EXPIRED);
        SortValue order = SortValue.parse(sort);
        Sort sorting = Sort.by(new Sort.Order(Sort.Direction.fromString(order.direction()), order.field()),
                new Sort.Order(Sort.Direction.ASC, "id"));
        Page<CompanyInvitation> result = invitations.findScoped(companyId,
                CompanyMembershipService.searchPattern(q), status, PageRequest.of(page, size, sorting));
        return new PageResponse<>(result.getContent().stream().map(CompanyInvitationService::toView).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public InvitationView get(UUID companyId, UUID invitationId, UUID actorId, String authenticatedRole) {
        authorizeAdministrator(companyId, actorId, authenticatedRole);
        CompanyInvitation invitation = invitations.findByIdAndCompanyId(invitationId, companyId)
                .orElseThrow(CompanyInvitationService::notFound);
        invitation.expire(clock.instant());
        return toView(invitation);
    }

    @Override
    @Transactional(readOnly = true)
    public InvitationTarget inspect(String rawToken) {
        Instant now = clock.instant();
        CompanyInvitation invitation = invitations.findByTokenHash(secrets.hash(rawToken))
                .filter(value -> value.liveAt(now)).orElseThrow(CompanyInvitationService::invalidToken);
        return new InvitationTarget(invitation.email());
    }

    @Override
    @Transactional
    public AcceptedMembership accept(String rawToken, UUID userId) {
        Instant now = clock.instant();
        CompanyInvitation invitation = invitations.lockByTokenHash(secrets.hash(rawToken))
                .orElseThrow(CompanyInvitationService::invalidToken);
        if (!invitation.liveAt(now)) {
            invitation.expire(now);
            throw invalidToken();
        }
        UserAccount user = users.findById(userId).filter(UserAccount::enabled)
                .orElseThrow(CompanyInvitationService::invitationConflict);
        if (user.role() != UserRole.RECRUITER) throw invitationConflict();
        if (!normalizeEmail(user.email()).equals(invitation.email())) throw invalidToken();
        CompanyMembership membership = membershipService.createAssociation(user, invitation.companyId(),
                MembershipRole.RECRUITER, now);
        users.markEmailVerified(user.id(), now);
        invitation.accept(user.id(), now);
        var company = companies.findById(invitation.companyId())
                .orElseThrow(CompanyInvitationService::invalidToken);
        return new AcceptedMembership(membership.id(), membership.companyId(), membership.membershipRole(),
                membership.active(), company.verificationStatus());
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

    private static InvitationView toView(CompanyInvitation invitation) {
        return new InvitationView(invitation.id(), invitation.companyId(), invitation.email(),
                invitation.status(), invitation.expiresAt(), invitation.createdAt());
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private record SortValue(String field, String direction) {
        static SortValue parse(String raw) {
            if (raw == null) return new SortValue("createdAt", "desc");
            String[] values = raw.split(",", -1);
            if (values.length != 2 || !(values[0].equals("createdAt") || values[0].equals("expiresAt"))
                    || !(values[1].equals("asc") || values[1].equals("desc"))) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Sort must be createdAt or expiresAt with asc or desc direction.");
            }
            return new SortValue(values[0], values[1]);
        }
    }

    static ApiException invitationPending() {
        return new ApiException(HttpStatus.CONFLICT, "INVITATION_PENDING",
                "A pending invitation already exists for this email.");
    }

    static ApiException invitationConflict() {
        return new ApiException(HttpStatus.CONFLICT, "INVITATION_CONFLICT",
                "The account is not eligible for this invitation.");
    }

    private static ApiException invalidToken() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TOKEN",
                "The token is invalid or expired.");
    }

    static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Invitation was not found.");
    }
}
