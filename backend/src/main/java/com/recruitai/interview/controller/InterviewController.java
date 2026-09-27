package com.recruitai.interview.controller;

import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.interview.dto.InterviewDtos.CreateInterviewRequest;
import com.recruitai.interview.dto.InterviewDtos.InterviewView;
import com.recruitai.interview.dto.InterviewDtos.PageResponse;
import com.recruitai.interview.dto.InterviewDtos.RespondRequest;
import com.recruitai.interview.dto.InterviewDtos.UpdateInterviewRequest;
import com.recruitai.interview.service.InterviewQueryParser;
import com.recruitai.interview.service.InterviewService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Validated
public class InterviewController {
    private final InterviewService interviews;
    private final InterviewQueryParser queries;

    public InterviewController(InterviewService interviews, InterviewQueryParser queries) {
        this.interviews = interviews;
        this.queries = queries;
    }

    @PostMapping("/applications/{applicationId}/interviews")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<InterviewView> schedule(@PathVariable UUID applicationId,
            @Valid @RequestBody CreateInterviewRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        InterviewView result = interviews.schedule(applicationId, user.userId(), user.role(), request);
        return ResponseEntity.created(URI.create("/api/v1/interviews/" + result.id()))
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @GetMapping("/interviews")
    @PreAuthorize("hasAnyRole('CANDIDATE','RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<PageResponse<InterviewView>> list(
            @RequestParam MultiValueMap<String, String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(interviews.list(user.userId(), user.role(), queries.parse(parameters)));
    }

    @GetMapping("/interviews/{id}")
    @PreAuthorize("hasAnyRole('CANDIDATE','RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<InterviewView> get(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(interviews.get(id, user.userId(), user.role()));
    }

    @PutMapping("/interviews/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<InterviewView> update(@PathVariable UUID id,
            @Valid @RequestBody UpdateInterviewRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(interviews.update(id, user.userId(), user.role(), request));
    }

    @PatchMapping("/interviews/{id}/response")
    @PreAuthorize("hasRole('CANDIDATE')")
    public ResponseEntity<InterviewView> respond(@PathVariable UUID id,
            @Valid @RequestBody RespondRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return privateOk(interviews.respond(id, user.userId(), user.role(), request));
    }

    private static <T> ResponseEntity<T> privateOk(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
