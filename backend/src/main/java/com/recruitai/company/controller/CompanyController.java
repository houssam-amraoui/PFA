package com.recruitai.company.controller;

import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.company.dto.CompanyDtos.CompanyView;
import com.recruitai.company.dto.CompanyDtos.CompanyResponse;
import com.recruitai.company.dto.CompanyDtos.CreateCompanyRequest;
import com.recruitai.company.dto.CompanyDtos.UpdateCompanyRequest;
import com.recruitai.company.dto.CompanyDtos.MemberView;
import com.recruitai.company.dto.CompanyDtos.PageResponse;
import com.recruitai.company.dto.CompanyDtos.InviteMemberRequest;
import com.recruitai.company.dto.CompanyDtos.InvitationView;
import com.recruitai.company.dto.CompanyDtos.UpdateMemberRequest;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.InvitationStatus;
import com.recruitai.company.service.CompanyInvitationService;
import com.recruitai.company.service.CompanyMembershipService;
import com.recruitai.company.service.CompanyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.validation.annotation.Validated;

@RestController
@RequestMapping("/api/v1/companies")
@Validated
public class CompanyController {
    private final CompanyService companies;
    private final CompanyMembershipService memberships;
    private final CompanyInvitationService invitations;

    public CompanyController(CompanyService companies, CompanyMembershipService memberships,
            CompanyInvitationService invitations) {
        this.companies = companies;
        this.memberships = memberships;
        this.invitations = invitations;
    }

    @PostMapping
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<CompanyView> create(@AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CreateCompanyRequest request) {
        CompanyView result = companies.create(user.userId(), user.role(), request);
        return ResponseEntity.created(URI.create("/api/v1/companies/" + result.id()))
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CompanyResponse> get(@PathVariable java.util.UUID id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        CompanyResponse result = companies.get(id, user == null ? null : user.userId(),
                user == null ? null : user.role());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(result);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<CompanyView> update(@PathVariable java.util.UUID id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody UpdateCompanyRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(companies.update(id, user.userId(), user.role(), request));
    }

    @GetMapping("/{id}/members")
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<PageResponse<MemberView>> members(@PathVariable java.util.UUID id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) MembershipRole role,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(memberships.list(id, user.userId(), user.role(), q, active, role, sort, page, size));
    }

    @GetMapping("/{id}/members/{memberId}")
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<MemberView> member(@PathVariable java.util.UUID id,
            @PathVariable java.util.UUID memberId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(memberships.get(id, memberId, user.userId(), user.role()));
    }

    @PatchMapping("/{id}/members/{memberId}")
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<MemberView> updateMember(@PathVariable java.util.UUID id,
            @PathVariable java.util.UUID memberId,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody UpdateMemberRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(memberships.updateActive(id, memberId, user.userId(), user.role(),
                        request.active(), request.version()));
    }

    @PostMapping("/{id}/members")
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<InvitationView> invite(@PathVariable java.util.UUID id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody InviteMemberRequest request) {
        InvitationView result = invitations.invite(id, user.userId(), user.role(), request.email());
        return ResponseEntity.created(URI.create("/api/v1/companies/" + id + "/invitations/" + result.id()))
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/{id}/invitations")
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<PageResponse<InvitationView>> invitations(@PathVariable java.util.UUID id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) InvitationStatus status,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(invitations.list(id, user.userId(), user.role(), q, status, sort, page, size));
    }

    @GetMapping("/{id}/invitations/{invitationId}")
    @PreAuthorize("hasRole('COMPANY_ADMIN')")
    public ResponseEntity<InvitationView> invitation(@PathVariable java.util.UUID id,
            @PathVariable java.util.UUID invitationId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(invitations.get(id, invitationId, user.userId(), user.role()));
    }
}
