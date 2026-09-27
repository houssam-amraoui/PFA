package com.recruitai.candidate;

import com.recruitai.candidate.api.*;
import com.recruitai.candidate.controller.*;
import com.recruitai.candidate.dto.CandidateDtos.*;
import com.recruitai.candidate.service.CandidateProfileService;
import com.recruitai.common.exception.*;
import com.recruitai.common.security.*;
import java.time.Instant;
import java.util.*;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = CandidateProfileController.class,
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
        properties = "recruitai.security.allowed-origins=https://frontend.example")
@Import({SecurityConfiguration.class, ApiProblems.class, GlobalExceptionHandler.class, CandidateExceptionHandler.class})
@EnableConfigurationProperties(SecurityProperties.class)
class CandidateProfileControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CandidateProfileService profiles;
    UUID userId = UUID.randomUUID();

    @Test
    void candidateCanReadOnlyOwnCurrentProfileAndResponseIsPrivate() throws Exception {
        when(profiles.getCurrent(userId, "CANDIDATE")).thenReturn(view());
        mvc.perform(get("/api/v1/candidates/me").with(candidate()))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.profileVisibility").value("PRIVATE"));
        verify(profiles).getCurrent(userId, "CANDIDATE");
    }

    @Test
    void recruiterCannotReadOrEditCandidateOwnedProfile() throws Exception {
        mvc.perform(get("/api/v1/candidates/me").with(role("RECRUITER"))).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/candidates/me").with(role("RECRUITER")).with(csrf())
                .contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(profiles);
    }

    @Test
    void unknownFieldsAndMissingCollectionsAreRejectedBeforeService() throws Exception {
        mvc.perform(put("/api/v1/candidates/me").with(candidate()).with(csrf())
                        .contentType("application/json")
                        .content("{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\",\"profileVisibility\":\"PRIVATE\",\"version\":0,\"role\":\"PLATFORM_ADMIN\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        verifyNoInteractions(profiles);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor candidate() { return role("CANDIDATE"); }
    private org.springframework.test.web.servlet.request.RequestPostProcessor role(String role) {
        AuthenticatedUser principal = new AuthenticatedUser(userId, UUID.randomUUID(), role, 0);
        return authentication(UsernamePasswordAuthenticationToken.authenticated(principal, "token",
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
    private CandidateProfileView view() {
        return new CandidateProfileView(UUID.randomUUID(), userId, "ada@example.com", "Ada", "Lovelace",
                null, null, null, null, null, null, null, List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), Set.of(), Set.of(), ProfileVisibility.PRIVATE, 0, null, null,
                new ReadinessView(Readiness.NOT_READY, Readiness.NOT_READY, "NO_ANALYZED_PROFILE", null), Instant.now());
    }
}
