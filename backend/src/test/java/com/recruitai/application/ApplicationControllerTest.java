package com.recruitai.application;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.application.controller.ApplicationController;
import com.recruitai.application.dto.ApplicationDtos.CandidateApplication;
import com.recruitai.application.dto.ApplicationDtos.CompanyCard;
import com.recruitai.application.dto.ApplicationDtos.JobCard;
import com.recruitai.application.dto.ApplicationDtos.NoteAuthor;
import com.recruitai.application.dto.ApplicationDtos.NoteView;
import com.recruitai.application.dto.ApplicationDtos.PageResponse;
import com.recruitai.application.dto.ApplicationDtos.SubmittedCv;
import com.recruitai.application.service.ApplicationQueryParser;
import com.recruitai.application.service.ApplicationService;
import com.recruitai.application.service.CandidateApplicationQuery;
import com.recruitai.application.service.ApplicationQueryParser.NoteQuery;
import com.recruitai.common.exception.ApiProblems;
import com.recruitai.common.exception.GlobalExceptionHandler;
import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.common.security.SecurityConfiguration;
import com.recruitai.common.security.SecurityProperties;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ApplicationController.class,
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
        properties = "recruitai.security.allowed-origins=https://frontend.example")
@Import({SecurityConfiguration.class, ApiProblems.class, GlobalExceptionHandler.class})
@EnableConfigurationProperties(SecurityProperties.class)
class ApplicationControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean ApplicationService applications;
    @MockitoBean ApplicationQueryParser queries;
    private final UUID userId = UUID.randomUUID();
    private final UUID jobId = UUID.randomUUID();
    private final UUID applicationId = UUID.randomUUID();
    private final UUID cvId = UUID.randomUUID();

    @Test
    void candidateSubmitsAndReceivesLocationAndPrivateCaching() throws Exception {
        when(applications.submit(eq(jobId), eq(userId), eq("CANDIDATE"), any())).thenReturn(detail());

        mvc.perform(post("/api/v1/jobs/{id}/applications", jobId)
                        .with(role("CANDIDATE")).with(csrf())
                        .contentType("application/json")
                        .content("{\"cvId\":\"" + cvId + "\",\"coverLetter\":\"Hello\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/applications/" + applicationId))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.currentStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$.cv.id").value(cvId.toString()))
                .andExpect(jsonPath("$.notes").doesNotExist())
                .andExpect(jsonPath("$.noteCount").doesNotExist());
    }

    @Test
    void listRejectsUnknownFiltersThroughParser() throws Exception {
        when(queries.candidate(any())).thenCallRealMethod();

        mvc.perform(get("/api/v1/candidates/me/applications?unexpected=true")
                        .with(role("CANDIDATE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(applications);
    }

    @Test
    void candidateCanReadOwnedPaginatedList() throws Exception {
        CandidateApplicationQuery query = new CandidateApplicationQuery(Set.of(), null, null,
                "submittedAt", "desc", 0, 20);
        when(queries.candidate(any())).thenReturn(query);
        when(applications.list(userId, "CANDIDATE", query))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get("/api/v1/candidates/me/applications").with(role("CANDIDATE")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.items").isArray());
    }

    @Test
    void platformAdministratorCannotUseHiringApplicationEndpoints() throws Exception {
        mvc.perform(get("/api/v1/applications/{id}", applicationId).with(role("PLATFORM_ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(applications);
    }

    @Test
    void candidateCanWithdrawButCannotSetRecruiterStatus() throws Exception {
        when(applications.withdraw(eq(applicationId), eq(userId), eq("CANDIDATE"), any())).thenReturn(detail());

        mvc.perform(post("/api/v1/applications/{id}/withdraw", applicationId)
                        .with(role("CANDIDATE")).with(csrf()).contentType("application/json")
                        .content("{\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"));
        mvc.perform(patch("/api/v1/applications/{id}/status", applicationId)
                        .with(role("CANDIDATE")).with(csrf()).contentType("application/json")
                        .content("{\"status\":\"UNDER_REVIEW\",\"note\":null,\"version\":0}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void recruiterCreatesPrivateNoteWithLocation() throws Exception {
        UUID noteId = UUID.randomUUID();
        Instant now = Instant.parse("2026-09-26T08:00:00Z");
        NoteView note = new NoteView(noteId, 0, new NoteAuthor(userId, "Rachid Recruiter"),
                "Strong profile", now, now, true);
        when(applications.createNote(eq(applicationId), eq(userId), eq("RECRUITER"), any())).thenReturn(note);

        mvc.perform(post("/api/v1/applications/{id}/notes", applicationId)
                        .with(role("RECRUITER")).with(csrf()).contentType("application/json")
                        .content("{\"content\":\"Strong profile\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/applications/" + applicationId + "/notes/" + noteId))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.content").value("Strong profile"))
                .andExpect(jsonPath("$.canEdit").value(true));
    }

    @Test
    void candidateCannotAccessPrivateNotes() throws Exception {
        mvc.perform(get("/api/v1/applications/{id}/notes", applicationId).with(role("CANDIDATE")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/applications/{id}/notes/{noteId}", applicationId, UUID.randomUUID())
                        .with(role("CANDIDATE")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(applications);
    }

    @Test
    void recruiterListsPrivateNotesWithValidatedQuery() throws Exception {
        NoteQuery query = new NoteQuery("createdAt", "desc", 0, 20);
        when(queries.notes(any())).thenReturn(query);
        when(applications.listNotes(applicationId, userId, "RECRUITER", query))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0));

        mvc.perform(get("/api/v1/applications/{id}/notes", applicationId).with(role("RECRUITER")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.items").isArray());
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor role(String role) {
        AuthenticatedUser principal = new AuthenticatedUser(userId, UUID.randomUUID(), role, 0);
        return authentication(UsernamePasswordAuthenticationToken.authenticated(principal, "token",
                List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    private CandidateApplication detail() {
        Instant now = Instant.parse("2026-09-26T08:00:00Z");
        UUID companyId = UUID.randomUUID();
        return new CandidateApplication(applicationId, 0,
                new JobCard(jobId, "Backend Engineer", new CompanyCard(companyId, "Atlas")),
                ApplicationStatus.SUBMITTED, now, now, "Hello",
                new SubmittedCv(cvId, "resume.pdf", "application/pdf", 42), true);
    }
}
