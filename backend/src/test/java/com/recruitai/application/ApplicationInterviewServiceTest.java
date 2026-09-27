package com.recruitai.application;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.application.api.ApplicationStatusChanged;
import com.recruitai.application.entity.ApplicationStatusHistory;
import com.recruitai.application.entity.JobApplication;
import com.recruitai.application.repository.ApplicationStatusHistoryRepository;
import com.recruitai.application.repository.JobApplicationRepository;
import com.recruitai.application.service.ApplicationInterviewService;
import com.recruitai.candidate.api.CandidateApplicationAccess;
import com.recruitai.candidate.api.CandidateMatchingAccess;
import com.recruitai.candidate.api.CandidateMatchingAccess.CandidateMatchSource;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanyMembershipSnapshot;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobApplicationAccess;
import com.recruitai.job.api.JobApplicationAccess.ApplicationJob;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationInterviewServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-26T08:00:00Z");
    @Mock JobApplicationRepository applications;
    @Mock ApplicationStatusHistoryRepository history;
    @Mock CandidateApplicationAccess candidateOwners;
    @Mock CandidateMatchingAccess candidates;
    @Mock JobApplicationAccess jobs;
    @Mock CompanyMembershipReader memberships;
    @Mock ApplicationEventPublisher events;
    private ApplicationInterviewService service;
    private UUID recruiterId;
    private UUID candidateUserId;
    private JobApplication application;
    private ApplicationJob job;

    @BeforeEach
    void setUp() {
        service = new ApplicationInterviewService(applications, history, candidateOwners,
                candidates, jobs, memberships, events);
        recruiterId = UUID.randomUUID();
        candidateUserId = UUID.randomUUID();
        UUID profileId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        application = new JobApplication(profileId, jobId, UUID.randomUUID(), null, NOW.minusSeconds(3600));
        application.transitionByRecruiter(ApplicationStatus.UNDER_REVIEW, NOW.minusSeconds(1800));
        application.transitionByRecruiter(ApplicationStatus.SHORTLISTED, NOW.minusSeconds(900));
        job = new ApplicationJob(jobId, UUID.randomUUID(), "Backend Engineer", "Atlas Labs");
    }

    @Test
    void firstScheduleTransitionsShortlistedApplicationAndPublishesStatusEvent() {
        allowRecruiter(true);
        when(applications.saveAndFlush(application)).thenReturn(application);
        when(history.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.schedule(application.id(), recruiterId, "RECRUITER", 0, NOW);

        assertThat(result.status()).isEqualTo(ApplicationStatus.INTERVIEW);
        ArgumentCaptor<ApplicationStatusHistory> change = ArgumentCaptor.forClass(ApplicationStatusHistory.class);
        verify(history).saveAndFlush(change.capture());
        assertThat(change.getValue().fromStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
        assertThat(change.getValue().toStatus()).isEqualTo(ApplicationStatus.INTERVIEW);
        ArgumentCaptor<ApplicationStatusChanged> event = ArgumentCaptor.forClass(ApplicationStatusChanged.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().candidateUserId()).isEqualTo(candidateUserId);
    }

    @Test
    void staleApplicationVersionIsRejectedBeforeStatusMutation() {
        allowRecruiter(false);

        assertThatThrownBy(() -> service.schedule(application.id(), recruiterId, "RECRUITER", 1, NOW))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("VERSION_CONFLICT"));
        assertThat(application.currentStatus()).isEqualTo(ApplicationStatus.SHORTLISTED);
        verifyNoInteractions(history, events);
    }

    private void allowRecruiter(boolean includeCandidate) {
        when(applications.findById(application.id())).thenReturn(Optional.of(application));
        when(applications.lockById(application.id())).thenReturn(Optional.of(application));
        when(jobs.findByIds(Set.of(job.id()))).thenReturn(Map.of(job.id(), job));
        when(memberships.findByUserId(recruiterId)).thenReturn(Optional.of(new CompanyMembershipSnapshot(
                UUID.randomUUID(), job.companyId(), MembershipRole.RECRUITER, true,
                VerificationStatus.VERIFIED)));
        if (includeCandidate) {
            when(candidates.findById(application.candidateProfileId())).thenReturn(Optional.of(
                    new CandidateMatchSource(application.candidateProfileId(), candidateUserId, "Amina Candidate",
                            null, null, null, null, null, null, null, true, 0, null,
                            List.of(), List.of(), List.of(), List.of(), List.of(), Set.of(), List.of(), NOW)));
        }
    }
}
