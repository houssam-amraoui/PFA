package com.recruitai.dashboard.controller;

import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.dashboard.dto.DashboardDtos.CandidateDashboard;
import com.recruitai.dashboard.dto.DashboardDtos.CompanyDashboard;
import com.recruitai.dashboard.service.DashboardService;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class DashboardController {
    private final DashboardService dashboards;

    public DashboardController(DashboardService dashboards) {
        this.dashboards = dashboards;
    }

    @GetMapping("/candidates/me/dashboard")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<CandidateDashboard> candidate(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(dashboards.candidate(user.userId(), user.role()));
    }

    @GetMapping("/companies/{companyId}/dashboard")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<CompanyDashboard> company(@PathVariable UUID companyId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(dashboards.company(companyId, user.userId(), user.role()));
    }
}
