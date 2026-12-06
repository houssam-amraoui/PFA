package com.recruitai.company.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.entity.CompanyMembership;
import com.recruitai.company.dto.CompanyDtos.MemberView;
import com.recruitai.company.dto.CompanyDtos.MemberIdentity;
import com.recruitai.company.dto.CompanyDtos.PageResponse;
import com.recruitai.company.repository.CompanyMembershipRepository;
import com.recruitai.company.repository.CompanyMembershipRepository.MemberRow;
import com.recruitai.company.repository.CompanyRepository;
import com.recruitai.user.api.UserAccount;
import com.recruitai.user.api.UserAccountService;
import com.recruitai.user.api.UserRole;
import java.time.Instant;
import java.time.Clock;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyMembershipService {
    private final CompanyMembershipRepository memberships;
    private final UserAccountService users;
    private final CompanyRepository companies;
    private final Clock clock;

    public CompanyMembershipService(CompanyMembershipRepository memberships, UserAccountService users,
            CompanyRepository companies, Clock clock) {
        this.memberships = memberships;
        this.users = users;
        this.companies = companies;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<MemberView> list(UUID companyId, UUID actorId, String authenticatedRole,
            String q, Boolean active, MembershipRole role, String sort, int page, int size) {
        authorizeAdministrator(companyId, actorId, authenticatedRole);
        SortValue order = SortValue.parse(sort);
        String search = searchPattern(q);
        Page<MemberRow> rows = memberships.findMemberRows(companyId, search, active,
                role == null ? null : role.name(), order.field(), order.direction(),
                PageRequest.of(page, size));
        long activeEnabledAdmins = memberships.countActiveEnabledAdministrators(companyId);
        return new PageResponse<>(rows.getContent().stream()
                .map(row -> toView(row, activeEnabledAdmins)).toList(), rows.getNumber(), rows.getSize(),
                rows.getTotalElements(), rows.getTotalPages());
    }

    @Transactional(readOnly = true)
    public MemberView get(UUID companyId, UUID memberId, UUID actorId, String authenticatedRole) {
        authorizeAdministrator(companyId, actorId, authenticatedRole);
        CompanyMembership membership = memberships.findByIdAndCompanyId(memberId, companyId)
                .orElseThrow(CompanyMembershipService::memberNotFound);
        UserAccount user = users.findById(membership.userId())
                .orElseThrow(CompanyMembershipService::memberNotFound);
        return toView(membership, user, memberships.countActiveEnabledAdministrators(companyId));
    }

    @Transactional
    public MemberView updateActive(UUID companyId, UUID memberId, UUID actorId,
            String authenticatedRole, boolean active, long expectedVersion) {
        UserAccount actor = users.findById(actorId).filter(UserAccount::enabled)
                .orElseThrow(() -> new AccessDeniedException("Company administrator access required"));
        if (actor.role() != UserRole.COMPANY_ADMIN
                || !UserRole.COMPANY_ADMIN.name().equals(authenticatedRole)) {
            throw new AccessDeniedException("Company administrator access required");
        }
        companies.lockById(companyId).orElseThrow(CompanyMembershipService::memberNotFound);
        memberships.findByCompanyIdAndUserId(companyId, actorId)
                .filter(CompanyMembership::active)
                .filter(value -> value.membershipRole() == MembershipRole.COMPANY_ADMIN)
                .orElseThrow(CompanyMembershipService::memberNotFound);
        CompanyMembership membership = memberships.lockByIdAndCompanyId(memberId, companyId)
                .orElseThrow(CompanyMembershipService::memberNotFound);
        UserAccount user = users.findById(membership.userId())
                .orElseThrow(CompanyMembershipService::memberNotFound);
        if (membership.version() != expectedVersion) {
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                    "The membership changed. Refresh before retrying.");
        }
        if (membership.active() == active) {
            return toView(membership, user, memberships.countActiveEnabledAdministrators(companyId));
        }
        if (active && !user.enabled()) {
            throw new ApiException(HttpStatus.CONFLICT, "STATE_CONFLICT",
                    "A disabled account cannot be activated for a company.");
        }
        if (!active && membership.membershipRole() == MembershipRole.COMPANY_ADMIN
                && memberships.countActiveEnabledAdministrators(companyId) <= 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LAST_COMPANY_ADMIN",
                    "The last active company administrator cannot be deactivated.");
        }
        membership.changeActive(active, clock.instant());
        memberships.saveAndFlush(membership);
        return toView(membership, user, memberships.countActiveEnabledAdministrators(companyId));
    }

    private void authorizeAdministrator(UUID companyId, UUID actorId, String authenticatedRole) {
        UserAccount actor = users.findById(actorId).filter(UserAccount::enabled)
                .orElseThrow(() -> new AccessDeniedException("Company administrator access required"));
        CompanyMembership membership = memberships.findByCompanyIdAndUserId(companyId, actorId)
                .filter(CompanyMembership::active)
                .filter(value -> value.membershipRole() == MembershipRole.COMPANY_ADMIN)
                .orElseThrow(CompanyMembershipService::memberNotFound);
        if (actor.role() != UserRole.COMPANY_ADMIN
                || !UserRole.COMPANY_ADMIN.name().equals(authenticatedRole)) {
            throw new AccessDeniedException("Company administrator access required");
        }
    }

    private static MemberView toView(MemberRow row, long activeEnabledAdmins) {
        UserRole userRole = UserRole.valueOf(row.getUserRole());
        MembershipRole membershipRole = MembershipRole.valueOf(row.getMembershipRole());
        var identity = new MemberIdentity(UUID.fromString(row.getUserId()),
                row.getFirstName(), row.getLastName(), row.getEmail(), userRole,
                row.getUserEnabled(), row.getEmailVerifiedAt() != null, row.getUserVersion());
        return new MemberView(UUID.fromString(row.getMemberId()), UUID.fromString(row.getCompanyId()), identity, membershipRole,
                row.getActive(), row.getMembershipVersion(), row.getCreatedAt(),
                canChangeActive(membershipRole, row.getActive(), row.getUserEnabled(), activeEnabledAdmins));
    }

    private static MemberView toView(CompanyMembership membership, UserAccount user,
            long activeEnabledAdmins) {
        var identity = new MemberIdentity(user.id(), user.firstName(),
                user.lastName(), user.email(), user.role(), user.enabled(), user.emailVerified(), user.version());
        return new MemberView(membership.id(), membership.companyId(), identity,
                membership.membershipRole(), membership.active(), membership.version(),
                membership.createdAt(), canChangeActive(membership.membershipRole(), membership.active(),
                        user.enabled(), activeEnabledAdmins));
    }

    private static boolean canChangeActive(MembershipRole role, boolean active,
            boolean userEnabled, long activeEnabledAdmins) {
        if (!active && !userEnabled) return false;
        return role != MembershipRole.COMPANY_ADMIN || !active || activeEnabledAdmins > 1;
    }

    static String searchPattern(String q) {
        if (q == null) return null;
        String value = q.trim();
        if (value.isEmpty() || value.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Search text must contain between 1 and 200 characters.");
        }
        return "%" + value.toLowerCase(java.util.Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }

    private record SortValue(String field, String direction) {
        static SortValue parse(String raw) {
            if (raw == null) return new SortValue("createdAt", "desc");
            String[] values = raw.split(",", -1);
            if (values.length != 2 || !(values[0].equals("createdAt") || values[0].equals("lastName"))
                    || !(values[1].equals("asc") || values[1].equals("desc"))) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                        "Sort must be createdAt or lastName with asc or desc direction.");
            }
            return new SortValue(values[0], values[1]);
        }
    }

    private static ApiException memberNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Company member was not found.");
    }

    @Transactional
    public CompanyMembership createAssociation(UserAccount user, UUID companyId,
            MembershipRole membershipRole, Instant now) {
        if (!roleMatches(user.role(), membershipRole)) {
            throw new ApiException(HttpStatus.CONFLICT, "INVITATION_CONFLICT",
                    "The account role is not eligible for this company membership.");
        }
        if (memberships.existsByUserId(user.id())) {
            throw membershipExists();
        }
        try {
            return memberships.saveAndFlush(new CompanyMembership(
                    user.id(), companyId, membershipRole, now));
        } catch (DataIntegrityViolationException exception) {
            throw membershipExists();
        }
    }

    private static boolean roleMatches(UserRole userRole, MembershipRole membershipRole) {
        return switch (membershipRole) {
            case RECRUITER -> userRole == UserRole.RECRUITER;
            case COMPANY_ADMIN -> userRole == UserRole.COMPANY_ADMIN;
        };
    }

    static ApiException membershipExists() {
        return new ApiException(HttpStatus.CONFLICT, "MEMBERSHIP_EXISTS",
                "The account already has a company association.");
    }
}
