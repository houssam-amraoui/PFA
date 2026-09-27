package com.recruitai.company;

import com.recruitai.common.exception.ApiProblems;
import com.recruitai.common.exception.GlobalExceptionHandler;
import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.common.security.SecurityConfiguration;
import com.recruitai.common.security.SecurityProperties;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.company.api.InvitationStatus;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.controller.CompanyController;
import com.recruitai.company.dto.CompanyDtos.CompanyCapabilities;
import com.recruitai.company.dto.CompanyDtos.CompanyView;
import com.recruitai.company.dto.CompanyDtos.PublicCompany;
import com.recruitai.company.dto.CompanyDtos.InvitationView;
import com.recruitai.company.dto.CompanyDtos.MemberView;
import com.recruitai.company.dto.CompanyDtos.MemberIdentity;
import com.recruitai.company.dto.CompanyDtos.PageResponse;
import com.recruitai.company.service.CompanyService;
import com.recruitai.company.service.CompanyMembershipService;
import com.recruitai.company.service.CompanyInvitationService;
import java.time.Instant;
import java.util.List;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CompanyController.class,
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
        properties = "recruitai.security.allowed-origins=https://frontend.example")
@Import({SecurityConfiguration.class, ApiProblems.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(SecurityProperties.class)
class CompanyControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CompanyService companies;
    @MockitoBean CompanyMembershipService memberships;
    @MockitoBean CompanyInvitationService invitations;
    UUID userId = UUID.randomUUID();
    UUID companyId = UUID.randomUUID();

    @Test
    void publicCanReadVerifiedCompanyProjection() throws Exception {
        when(companies.get(companyId, null, null)).thenReturn(new PublicCompany(
                companyId, "Atlas", null, "Technology", "https://example.com", "Casablanca", "MA", null));

        mvc.perform(get("/api/v1/companies/{id}", companyId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.id").value(companyId.toString()))
                .andExpect(jsonPath("$.name").value("Atlas"))
                .andExpect(jsonPath("$.verificationStatus").doesNotExist());
    }

    @Test
    void setupCompanyAdminCanCreateAndReceivesLocation() throws Exception {
        when(companies.create(eq(userId), eq("COMPANY_ADMIN"), any())).thenReturn(view());

        mvc.perform(post("/api/v1/companies").with(role("COMPANY_ADMIN")).with(csrf())
                        .contentType("application/json")
                        .content("{\"name\":\"Atlas\",\"description\":null,\"industry\":null,\"website\":null,\"city\":null,\"country\":null}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/companies/" + companyId))
                .andExpect(jsonPath("$.verificationStatus").value("PENDING"));
        verify(companies).create(eq(userId), eq("COMPANY_ADMIN"), any());
    }

    @Test
    void recruiterCannotCreateOrUpdateCompany() throws Exception {
        mvc.perform(post("/api/v1/companies").with(role("RECRUITER")).with(csrf())
                        .contentType("application/json").content("{\"name\":\"Atlas\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/companies/{id}", companyId).with(role("RECRUITER")).with(csrf())
                        .contentType("application/json").content("{\"name\":\"Atlas\",\"version\":0}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(companies);
    }

    @Test
    void companyAdminCanListInviteAndDeactivateMembers() throws Exception {
        UUID memberId = UUID.randomUUID();
        Instant now = Instant.parse("2026-09-24T00:00:00Z");
        var identity = new MemberIdentity(UUID.randomUUID(),
                "Rita", "Recruiter", "rita@example.com", com.recruitai.user.api.UserRole.RECRUITER,
                true, true, 0);
        MemberView member = new MemberView(memberId, companyId, identity, MembershipRole.RECRUITER,
                true, 2, now, true);
        when(memberships.list(eq(companyId), eq(userId), eq("COMPANY_ADMIN"), eq("rita"),
                eq(true), eq(MembershipRole.RECRUITER), eq("lastName,asc"), eq(0), eq(20)))
                .thenReturn(new PageResponse<>(List.of(member), 0, 20, 1, 1));
        when(memberships.updateActive(companyId, memberId, userId, "COMPANY_ADMIN", false, 2))
                .thenReturn(new MemberView(memberId, companyId, identity, MembershipRole.RECRUITER,
                        false, 3, now, true));
        InvitationView invitation = new InvitationView(UUID.randomUUID(), companyId,
                "new@example.com", InvitationStatus.PENDING, now.plusSeconds(3600), now);
        when(invitations.invite(companyId, userId, "COMPANY_ADMIN", "new@example.com"))
                .thenReturn(invitation);

        mvc.perform(get("/api/v1/companies/{id}/members", companyId).with(role("COMPANY_ADMIN"))
                        .queryParam("q", "rita").queryParam("active", "true")
                        .queryParam("role", "RECRUITER").queryParam("sort", "lastName,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].user.email").value("rita@example.com"))
                .andExpect(jsonPath("$.totalElements").value(1));

        mvc.perform(post("/api/v1/companies/{id}/members", companyId)
                        .with(role("COMPANY_ADMIN")).with(csrf()).contentType("application/json")
                        .content("{\"email\":\"new@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/companies/" + companyId
                        + "/invitations/" + invitation.id()))
                .andExpect(jsonPath("$.status").value("PENDING"));

        mvc.perform(patch("/api/v1/companies/{id}/members/{memberId}", companyId, memberId)
                        .with(role("COMPANY_ADMIN")).with(csrf()).contentType("application/json")
                        .content("{\"active\":false,\"version\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.version").value(3));
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor role(String role) {
        AuthenticatedUser principal = new AuthenticatedUser(userId, UUID.randomUUID(), role, 0);
        return authentication(UsernamePasswordAuthenticationToken.authenticated(principal, "token",
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private CompanyView view() {
        Instant now = Instant.parse("2026-09-24T00:00:00Z");
        return new CompanyView(companyId, "Atlas", null, null, null, null, null, null, 0,
                VerificationStatus.PENDING, null, now, now,
                new CompanyCapabilities(true, true, false));
    }
}
