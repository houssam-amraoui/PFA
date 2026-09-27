package com.recruitai.application.controller;

import com.recruitai.application.dto.ApplicationDtos.ApplicationCard;
import com.recruitai.application.dto.ApplicationDtos.CandidateApplication;
import com.recruitai.application.dto.ApplicationDtos.CreateNoteRequest;
import com.recruitai.application.dto.ApplicationDtos.HistoryEntry;
import com.recruitai.application.dto.ApplicationDtos.NoteView;
import com.recruitai.application.dto.ApplicationDtos.PageResponse;
import com.recruitai.application.dto.ApplicationDtos.SubmitApplicationRequest;
import com.recruitai.application.dto.ApplicationDtos.RecruiterApplication;
import com.recruitai.application.dto.ApplicationDtos.RecruiterApplicationCard;
import com.recruitai.application.dto.ApplicationDtos.UpdateStatusRequest;
import com.recruitai.application.dto.ApplicationDtos.UpdateNoteRequest;
import com.recruitai.application.dto.ApplicationDtos.WithdrawApplicationRequest;
import com.recruitai.application.service.ApplicationQueryParser;
import com.recruitai.application.service.ApplicationService;
import com.recruitai.common.security.AuthenticatedUser;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Validated
public class ApplicationController {
    private final ApplicationService applications;
    private final ApplicationQueryParser queries;

    public ApplicationController(ApplicationService applications, ApplicationQueryParser queries) {
        this.applications = applications;
        this.queries = queries;
    }

    @PostMapping("/jobs/{jobId}/applications")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<CandidateApplication> submit(@PathVariable UUID jobId,
            @Valid @RequestBody SubmitApplicationRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        CandidateApplication result = applications.submit(jobId, user.userId(), user.role(), request);
        return ResponseEntity.created(URI.create("/api/v1/applications/" + result.id()))
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/candidates/me/applications")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<PageResponse<ApplicationCard>> list(
            @RequestParam MultiValueMap<String, String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(applications.list(user.userId(), user.role(), queries.candidate(parameters)));
    }

    @GetMapping("/applications/{id}")
    @PreAuthorize("hasAnyRole('CANDIDATE','RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<?> get(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk("CANDIDATE".equals(user.role())
                ? applications.get(id, user.userId(), user.role())
                : applications.getForRecruiter(id, user.userId(), user.role()));
    }

    @GetMapping("/applications/{id}/history")
    @PreAuthorize("hasAnyRole('CANDIDATE','RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<PageResponse<HistoryEntry>> history(@PathVariable UUID id,
            @RequestParam MultiValueMap<String, String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(applications.history(id, user.userId(), user.role(), queries.history(parameters)));
    }

    @GetMapping("/applications/{id}/notes")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<PageResponse<NoteView>> notes(@PathVariable UUID id,
            @RequestParam MultiValueMap<String, String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(applications.listNotes(id, user.userId(), user.role(), queries.notes(parameters)));
    }

    @PostMapping("/applications/{id}/notes")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<NoteView> createNote(@PathVariable UUID id,
            @Valid @RequestBody CreateNoteRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        NoteView result = applications.createNote(id, user.userId(), user.role(), request);
        return ResponseEntity.created(URI.create("/api/v1/applications/" + id + "/notes/" + result.id()))
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/applications/{id}/notes/{noteId}")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<NoteView> getNote(@PathVariable UUID id, @PathVariable UUID noteId,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(applications.getNote(id, noteId, user.userId(), user.role()));
    }

    @PutMapping("/applications/{id}/notes/{noteId}")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<NoteView> updateNote(@PathVariable UUID id, @PathVariable UUID noteId,
            @Valid @RequestBody UpdateNoteRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(applications.updateNote(id, noteId, user.userId(), user.role(), request));
    }

    @PatchMapping("/applications/{id}/status")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<RecruiterApplication> updateStatus(@PathVariable UUID id,
            @Valid @RequestBody UpdateStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(applications.updateStatus(id, user.userId(), user.role(), request));
    }

    @PostMapping("/applications/{id}/withdraw")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<CandidateApplication> withdraw(@PathVariable UUID id,
            @Valid @RequestBody WithdrawApplicationRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(applications.withdraw(id, user.userId(), user.role(), request));
    }

    @GetMapping("/companies/{companyId}/applications")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<PageResponse<RecruiterApplicationCard>> listCompany(
            @PathVariable UUID companyId, @RequestParam MultiValueMap<String, String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(applications.listCompany(companyId, user.userId(), user.role(),
                queries.recruiter(parameters)));
    }

    private static <T> ResponseEntity<T> privateOk(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
