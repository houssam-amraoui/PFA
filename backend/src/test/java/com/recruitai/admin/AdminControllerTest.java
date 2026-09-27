package com.recruitai.admin;

import com.recruitai.admin.controller.AdminController;
import com.recruitai.admin.dto.AdminDtos.*;
import com.recruitai.admin.service.AdminQueryParser;
import com.recruitai.admin.service.AdminService;
import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.common.exception.ApiProblems;
import com.recruitai.common.exception.GlobalExceptionHandler;
import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.common.security.SecurityConfiguration;
import com.recruitai.common.security.SecurityProperties;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobStatus;
import com.recruitai.user.api.UserRole;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AdminController.class,
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
        properties = "recruitai.security.allowed-origins=https://frontend.example")
@Import({SecurityConfiguration.class, ApiProblems.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(SecurityProperties.class)
class AdminControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean AdminService admin;
    @MockitoBean AdminQueryParser queries;

    @Test
    void platformAdministratorCanReadDashboardWithPrivateCaching() throws Exception {
        Instant now = Instant.parse("2026-09-26T10:00:00Z");
        when(admin.dashboard()).thenReturn(new AdminDashboard(now,
                new UserCounts(4, 3, 1, Map.of(UserRole.CANDIDATE, 4L)),
                new CompanyCounts(2, Map.of(VerificationStatus.PENDING, 2L)),
                new JobCounts(5, Map.of(JobStatus.PUBLISHED, 5L)),
                new ApplicationCounts(6, Map.of(ApplicationStatus.SUBMITTED, 6L)), 0));

        mvc.perform(get("/api/v1/admin/dashboard").with(role("PLATFORM_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.users.total").value(4))
                .andExpect(jsonPath("$.companies.byVerification.PENDING").value(2))
                .andExpect(jsonPath("$.jobs.byStatus.PUBLISHED").value(5))
                .andExpect(jsonPath("$.applications.byStatus.SUBMITTED").value(6));
    }

    @Test
    void nonPlatformRoleCannotReadAdminEndpoint() throws Exception {
        mvc.perform(get("/api/v1/admin/dashboard").with(role("COMPANY_ADMIN")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        verifyNoInteractions(admin);
    }

    @Test
    void userListRejectsUnknownQueryParameter() throws Exception {
        when(queries.users(any())).thenCallRealMethod();

        mvc.perform(get("/api/v1/admin/users?unexpected=true").with(role("PLATFORM_ADMIN")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(admin);
    }

    @Test
    void everyAdminEndpointRejectsNonPlatformRoles() throws Exception {
        UUID id = UUID.randomUUID();
        String versionBody = "{\"reason\":\"policy\",\"version\":0}";
        List<MockHttpServletRequestBuilder> requests = List.of(
                get("/api/v1/admin/users"), get("/api/v1/admin/users/{id}", id),
                patch("/api/v1/admin/users/{id}/enabled", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false,\"reason\":\"policy\",\"version\":0}").with(csrf()),
                get("/api/v1/admin/companies"), get("/api/v1/admin/companies/{id}", id),
                patch("/api/v1/admin/companies/{id}/verification", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"VERIFIED\",\"reason\":null,\"version\":0}").with(csrf()),
                get("/api/v1/admin/jobs"), get("/api/v1/admin/jobs/{id}", id),
                post("/api/v1/admin/jobs/{id}/close", id).contentType(MediaType.APPLICATION_JSON)
                        .content(versionBody).with(csrf()),
                post("/api/v1/admin/jobs/{id}/archive", id).contentType(MediaType.APPLICATION_JSON)
                        .content(versionBody).with(csrf()));

        for (MockHttpServletRequestBuilder request : requests) {
            mvc.perform(request.with(role("CANDIDATE")))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        verifyNoInteractions(admin, queries);
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor role(String role) {
        var principal = new AuthenticatedUser(UUID.randomUUID(), UUID.randomUUID(), role, 0);
        var authentication = new UsernamePasswordAuthenticationToken(principal, "n/a",
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        return authentication(authentication);
    }
}
