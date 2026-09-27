package com.recruitai.job;

import com.recruitai.candidate.api.Readiness;
import com.recruitai.common.exception.ApiProblems;
import com.recruitai.common.exception.GlobalExceptionHandler;
import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.common.security.SecurityConfiguration;
import com.recruitai.common.security.SecurityProperties;
import com.recruitai.job.api.JobAction;
import com.recruitai.job.api.JobStatus;
import com.recruitai.job.controller.JobController;
import com.recruitai.job.dto.JobDtos.CompanyCard;
import com.recruitai.job.dto.JobDtos.Eligibility;
import com.recruitai.job.dto.JobDtos.ManagedJob;
import com.recruitai.job.dto.JobDtos.PageResponse;
import com.recruitai.job.dto.JobDtos.ReadinessView;
import com.recruitai.job.service.JobQueryParser;
import com.recruitai.job.service.JobService;
import com.recruitai.job.service.PublicJobQuery;
import java.time.Instant;
import java.util.List;
import java.util.Set;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = JobController.class,
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
        properties = "recruitai.security.allowed-origins=https://frontend.example")
@Import({SecurityConfiguration.class, ApiProblems.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(SecurityProperties.class)
class JobControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean JobService jobs;
    @MockitoBean JobQueryParser queries;
    private final UUID userId = UUID.randomUUID();
    private final UUID jobId = UUID.randomUUID();

    @Test
    void anonymousCanSearchAndReadEligibleJobs() throws Exception {
        PublicJobQuery query = new PublicJobQuery(null, Set.of(), Set.of(), Set.of(),
                null, null, null, null, null, Set.of(), "publishedAt", "desc", 0, 20);
        when(queries.publicQuery(any())).thenReturn(query);
        when(jobs.publicJobs(query, null)).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get("/api/v1/jobs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void recruiterCreatesDraftWithLocationAndNoStore() throws Exception {
        when(jobs.create(eq(userId), eq("RECRUITER"), any())).thenReturn(managed());

        mvc.perform(post("/api/v1/jobs").with(role("RECRUITER")).with(csrf())
                        .contentType("application/json")
                        .content("""
                                {"title":"Backend Engineer","description":null,"city":null,"country":null,
                                 "workMode":null,"contractType":null,"minimumExperienceYears":null,
                                 "educationLevel":null,"applicationDeadline":null,"skills":[],"languages":[]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/jobs/" + jobId))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void candidateCannotCreateManagedJob() throws Exception {
        mvc.perform(post("/api/v1/jobs").with(role("CANDIDATE")).with(csrf())
                        .contentType("application/json")
                        .content("{\"title\":\"Backend Engineer\",\"skills\":[],\"languages\":[]}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(jobs);
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor role(String role) {
        AuthenticatedUser principal = new AuthenticatedUser(userId, UUID.randomUUID(), role, 0);
        return authentication(UsernamePasswordAuthenticationToken.authenticated(principal, "token",
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private ManagedJob managed() {
        Instant now = Instant.parse("2026-09-24T12:00:00Z");
        return new ManagedJob(jobId, "Backend Engineer",
                new CompanyCard(UUID.randomUUID(), "Atlas", null), null, null,
                null, null, null, JobStatus.DRAFT, null, null,
                new Eligibility(false, "CANDIDATE_REQUIRED"), null, null, null,
                List.of(), List.of(), null, 0, now, now, userId,
                new ReadinessView(Readiness.NOT_READY, Readiness.NOT_READY,
                        "MATCHING_NOT_AVAILABLE", now),
                0, Set.of(JobAction.EDIT, JobAction.PUBLISH, JobAction.ARCHIVE));
    }
}
