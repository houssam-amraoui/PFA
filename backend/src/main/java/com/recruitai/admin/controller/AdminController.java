package com.recruitai.admin.controller;

import com.recruitai.admin.dto.AdminDtos.*;
import com.recruitai.admin.service.AdminService;
import com.recruitai.admin.service.AdminQueryParser;
import com.recruitai.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('PLATFORM_ADMIN')")
public class AdminController {
    private final AdminService admin;
    private final AdminQueryParser queries;

    public AdminController(AdminService admin, AdminQueryParser queries) {
        this.admin = admin;
        this.queries = queries;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminDashboard> dashboard() {
        return noStore(admin.dashboard());
    }

    @GetMapping("/users")
    public ResponseEntity<PageResponse<AdminUser>> users(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam MultiValueMap<String, String> parameters) {
        var query = queries.users(parameters);
        return noStore(admin.users(actor.userId(), query.q(), query.roles(), query.enabled(),
                query.sort(), query.page(), query.size()));
    }

    @GetMapping("/users/{userId}")
    public ResponseEntity<AdminUser> user(@PathVariable UUID userId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return noStore(admin.user(userId, actor.userId()));
    }

    @PatchMapping("/users/{userId}/enabled")
    public ResponseEntity<AdminUser> changeEnabled(@PathVariable UUID userId,
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ChangeEnabledRequest request) {
        return noStore(admin.changeEnabled(userId, actor.userId(), request));
    }

    @GetMapping("/companies")
    public ResponseEntity<PageResponse<AdminCompany>> companies(
            @RequestParam MultiValueMap<String, String> parameters) {
        var query = queries.companies(parameters);
        return noStore(admin.companies(query.q(), query.statuses(), query.sort(),
                query.page(), query.size()));
    }

    @GetMapping("/companies/{companyId}")
    public ResponseEntity<AdminCompany> company(@PathVariable UUID companyId) {
        return noStore(admin.company(companyId));
    }

    @PatchMapping("/companies/{companyId}/verification")
    public ResponseEntity<AdminCompany> decideCompany(@PathVariable UUID companyId,
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody VerificationRequest request) {
        return noStore(admin.decideCompany(companyId, actor.userId(), request));
    }

    @GetMapping("/jobs")
    public ResponseEntity<PageResponse<AdminJob>> jobs(
            @RequestParam MultiValueMap<String, String> parameters) {
        var query = queries.jobs(parameters);
        return noStore(admin.jobs(query.q(), query.statuses(), query.companyId(),
                query.verificationStatuses(), query.sort(), query.page(), query.size()));
    }

    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<AdminJob> job(@PathVariable UUID jobId) {
        return noStore(admin.job(jobId));
    }

    @PostMapping("/jobs/{jobId}/close")
    public ResponseEntity<AdminJob> closeJob(@PathVariable UUID jobId,
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ModerationRequest request) {
        return noStore(admin.moderateJob(jobId, actor.userId(),
                com.recruitai.job.api.JobModerationAction.CLOSE, request));
    }

    @PostMapping("/jobs/{jobId}/archive")
    public ResponseEntity<AdminJob> archiveJob(@PathVariable UUID jobId,
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ModerationRequest request) {
        return noStore(admin.moderateJob(jobId, actor.userId(),
                com.recruitai.job.api.JobModerationAction.ARCHIVE, request));
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
