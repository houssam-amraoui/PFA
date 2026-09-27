package com.recruitai.application.service;

import com.recruitai.application.api.ApplicationInterviewAccess;
import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.application.api.ApplicationStatusChanged;
import com.recruitai.application.entity.ApplicationStatusHistory;
import com.recruitai.application.entity.JobApplication;
import com.recruitai.application.repository.ApplicationStatusHistoryRepository;
import com.recruitai.application.repository.JobApplicationRepository;
import com.recruitai.candidate.api.CandidateApplicationAccess;
import com.recruitai.candidate.api.CandidateMatchingAccess;
import com.recruitai.candidate.api.CandidateMatchingAccess.CandidateMatchSource;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.job.api.JobApplicationAccess;
import com.recruitai.job.api.JobApplicationAccess.ApplicationJob;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationInterviewService implements ApplicationInterviewAccess {
    private final JobApplicationRepository applications;
    private final ApplicationStatusHistoryRepository history;
    private final CandidateApplicationAccess candidateOwners;
    private final CandidateMatchingAccess candidates;
    private final JobApplicationAccess jobs;
    private final CompanyMembershipReader memberships;
    private final ApplicationEventPublisher events;

    public ApplicationInterviewService(JobApplicationRepository applications,
            ApplicationStatusHistoryRepository history, CandidateApplicationAccess candidateOwners,
            CandidateMatchingAccess candidates, JobApplicationAccess jobs,
            CompanyMembershipReader memberships, ApplicationEventPublisher events) {
        this.applications = applications;
        this.history = history;
        this.candidateOwners = candidateOwners;
        this.candidates = candidates;
        this.jobs = jobs;
        this.memberships = memberships;
        this.events = events;
    }

    @Override
    @Transactional
    public InterviewApplication schedule(UUID applicationId, UUID actorUserId, String role,
            long expectedVersion, Instant changedAt) {
        JobApplication application = recruiterLocked(applicationId, actorUserId, role);
        if (application.version() != expectedVersion) throw versionConflict();
        ApplicationStatus previous = application.currentStatus();
        try {
            application.markInterviewScheduled(changedAt);
        } catch (ApiException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "APPLICATION_NOT_SCHEDULABLE",
                    "The application is not eligible for interview scheduling.");
        }
        InterviewApplication snapshot = snapshot(application);
        if (previous == ApplicationStatus.SHORTLISTED) {
            applications.saveAndFlush(application);
            ApplicationStatusHistory change = history.saveAndFlush(new ApplicationStatusHistory(application,
                    previous, ApplicationStatus.INTERVIEW, actorUserId, null, changedAt));
            events.publishEvent(new ApplicationStatusChanged(change.id(), application.id(),
                    snapshot.candidateProfileId(), snapshot.candidateUserId(), snapshot.jobId(),
                    snapshot.jobTitle(), snapshot.companyId(), previous, ApplicationStatus.INTERVIEW,
                    actorUserId, changedAt));
            snapshot = snapshot(application);
        }
        return snapshot;
    }

    @Override
    @Transactional
    public InterviewApplication lockForRecruiter(UUID applicationId, UUID actorUserId, String role) {
        return snapshot(recruiterLocked(applicationId, actorUserId, role));
    }

    @Override
    @Transactional
    public InterviewApplication lockForCandidate(UUID applicationId, UUID actorUserId, String role) {
        UUID profileId = requireCandidateProfileId(actorUserId, role);
        JobApplication application = applications.lockByIdAndCandidateProfileId(applicationId, profileId)
                .orElseThrow(ApplicationInterviewService::notFound);
        return snapshot(application);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewApplication requireForRecruiter(UUID applicationId, UUID actorUserId, String role) {
        if (!("RECRUITER".equals(role) || "COMPANY_ADMIN".equals(role))) throw notFound();
        JobApplication application = applications.findById(applicationId)
                .orElseThrow(ApplicationInterviewService::notFound);
        requireMembership(job(application.jobId()).companyId(), actorUserId, role);
        return snapshot(application);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewApplication requireForCandidate(UUID applicationId, UUID actorUserId, String role) {
        UUID profileId = requireCandidateProfileId(actorUserId, role);
        JobApplication application = applications.findByIdAndCandidateProfileId(applicationId, profileId)
                .orElseThrow(ApplicationInterviewService::notFound);
        return snapshot(application);
    }

    @Override
    @Transactional(readOnly = true)
    public UUID requireCandidateProfileId(UUID actorUserId, String role) {
        return candidateOwners.requireOwnedCandidate(actorUserId, role).profileId();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, InterviewApplication> findByIds(Collection<UUID> applicationIds) {
        if (applicationIds.isEmpty()) return Map.of();
        return applications.findAllById(applicationIds).stream().map(this::snapshot)
                .collect(Collectors.toUnmodifiableMap(InterviewApplication::id, Function.identity()));
    }

    private JobApplication recruiterLocked(UUID applicationId, UUID actorUserId, String role) {
        if (!("RECRUITER".equals(role) || "COMPANY_ADMIN".equals(role))) throw notFound();
        JobApplication visible = applications.findById(applicationId)
                .orElseThrow(ApplicationInterviewService::notFound);
        ApplicationJob job = job(visible.jobId());
        requireMembership(job.companyId(), actorUserId, role);
        JobApplication locked = applications.lockById(applicationId)
                .orElseThrow(ApplicationInterviewService::notFound);
        if (!locked.jobId().equals(job.id())) throw notFound();
        return locked;
    }

    private void requireMembership(UUID companyId, UUID actorUserId, String role) {
        var membership = memberships.findByUserId(actorUserId).orElseThrow(ApplicationInterviewService::notFound);
        if (!membership.active() || !membership.companyId().equals(companyId)
                || !membership.role().name().equals(role)) throw notFound();
    }

    private InterviewApplication snapshot(JobApplication application) {
        ApplicationJob job = job(application.jobId());
        CandidateMatchSource candidate = candidates.findById(application.candidateProfileId())
                .orElseThrow(() -> new IllegalStateException("Application references missing candidate"));
        return new InterviewApplication(application.id(), application.version(), application.currentStatus(),
                candidate.id(), candidate.userId(), candidate.displayName(), job.id(), job.title(),
                job.companyId(), job.companyName());
    }

    private ApplicationJob job(UUID jobId) {
        ApplicationJob job = jobs.findByIds(Set.of(jobId)).get(jobId);
        if (job == null) throw new IllegalStateException("Application references missing job");
        return job;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Application was not found.");
    }

    private static ApiException versionConflict() {
        return new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                "The application changed. Refresh before retrying.");
    }
}
