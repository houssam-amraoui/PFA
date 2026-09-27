package com.recruitai.job.controller;

import com.recruitai.common.security.AuthenticatedUser;
import com.recruitai.job.dto.JobDtos.CreateJobRequest;
import com.recruitai.job.dto.JobDtos.JobCard;
import com.recruitai.job.dto.JobDtos.JobResponse;
import com.recruitai.job.dto.JobDtos.ManagedJob;
import com.recruitai.job.dto.JobDtos.PageResponse;
import com.recruitai.job.dto.JobDtos.UpdateJobRequest;
import com.recruitai.job.dto.JobDtos.VersionRequest;
import com.recruitai.job.service.JobQueryParser;
import com.recruitai.job.service.JobService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
public class JobController {
    private final JobService jobs;
    private final JobQueryParser queries;

    public JobController(JobService jobs, JobQueryParser queries) {
        this.jobs = jobs;
        this.queries = queries;
    }

    @GetMapping("/jobs")
    public ResponseEntity<PageResponse<JobCard>> list(
            @RequestParam MultiValueMap<String, String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().body(jobs.publicJobs(queries.publicQuery(parameters),
                user == null ? null : user.role()));
    }

    @GetMapping("/jobs/{id}")
    public ResponseEntity<JobResponse> get(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        JobResponse result = jobs.get(id, user == null ? null : user.userId(),
                user == null ? null : user.role());
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (result instanceof ManagedJob) response.cacheControl(CacheControl.noStore());
        return response.body(result);
    }

    @GetMapping("/companies/{companyId}/jobs")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<PageResponse<ManagedJob>> companyJobs(@PathVariable UUID companyId,
            @RequestParam MultiValueMap<String, String> parameters,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(jobs.companyJobs(companyId, user.userId(), user.role(),
                        queries.companyQuery(parameters)));
    }

    @PostMapping("/jobs")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<ManagedJob> create(@AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody CreateJobRequest request) {
        ManagedJob result = jobs.create(user.userId(), user.role(), request);
        return ResponseEntity.created(URI.create("/api/v1/jobs/" + result.id()))
                .cacheControl(CacheControl.noStore()).body(result);
    }

    @PutMapping("/jobs/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<ManagedJob> update(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody UpdateJobRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(jobs.update(id, user.userId(), user.role(), request));
    }

    @PostMapping("/jobs/{id}/publish")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<ManagedJob> publish(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody VersionRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(jobs.publish(id, user.userId(), user.role(), request.version()));
    }

    @PostMapping("/jobs/{id}/close")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<ManagedJob> close(@PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody VersionRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(jobs.close(id, user.userId(), user.role(), request.version()));
    }

    @DeleteMapping("/jobs/{id}")
    @PreAuthorize("hasAnyRole('RECRUITER','COMPANY_ADMIN')")
    public ResponseEntity<Void> archive(@PathVariable UUID id,
            @RequestParam @PositiveOrZero long version,
            @AuthenticationPrincipal AuthenticatedUser user) {
        jobs.archive(id, user.userId(), user.role(), version);
        return ResponseEntity.noContent().build();
    }
}
