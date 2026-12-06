package com.recruitai.application;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.application.api.ApplicationStatusChanged;
import com.recruitai.application.api.ApplicationSubmitted;
import com.recruitai.application.dto.ApplicationDtos.CreateNoteRequest;
import com.recruitai.application.dto.ApplicationDtos.SubmitApplicationRequest;
import com.recruitai.application.dto.ApplicationDtos.UpdateStatusRequest;
import com.recruitai.application.dto.ApplicationDtos.WithdrawApplicationRequest;
import com.recruitai.application.dto.ApplicationDtos.UpdateNoteRequest;
import com.recruitai.application.entity.ApplicationStatusHistory;
import com.recruitai.application.entity.JobApplication;
import com.recruitai.application.entity.RecruiterNote;
import com.recruitai.application.repository.ApplicationStatusHistoryRepository;
import com.recruitai.application.repository.JobApplicationRepository;
import com.recruitai.application.repository.RecruiterNoteRepository;
import com.recruitai.application.service.ApplicationService;
import com.recruitai.application.service.CandidateApplicationQuery;
import com.recruitai.candidate.api.CandidateApplicationAccess;
import com.recruitai.candidate.api.CandidateApplicationAccess.CandidateOwner;
import com.recruitai.candidate.api.CandidateMatchingAccess;
import com.recruitai.candidate.api.CandidateMatchingAccess.CandidateMatchSource;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanyMembershipSnapshot;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.cv.api.CvApplicationAccess;
import com.recruitai.cv.api.CvApplicationAccess.ApplicationCv;
import com.recruitai.job.api.JobApplicationAccess;
import com.recruitai.job.api.JobApplicationAccess.ApplicationJob;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-26T08:00:00Z");
    @Mock JobApplicationRepository applications;
    @Mock ApplicationStatusHistoryRepository history;
    @Mock RecruiterNoteRepository notes;
    @Mock CandidateApplicationAccess candidates;
    @Mock CandidateMatchingAccess candidateProfiles;
    @Mock CompanyMembershipReader memberships;
    @Mock JobApplicationAccess jobs;
    @Mock CvApplicationAccess cvs;
    @Mock ApplicationEventPublisher events;
    private ApplicationService service;
    private UUID userId;
    private UUID profileId;
    private UUID jobId;
    private UUID cvId;
    private CandidateOwner owner;
    private ApplicationJob job;
    private ApplicationCv cv;

    @BeforeEach
    void setUp() {
        service = new ApplicationService(applications, history, notes, candidates, candidateProfiles, memberships,
                jobs, cvs, events, Clock.fixed(NOW, ZoneOffset.UTC));
        userId = UUID.randomUUID(); profileId = UUID.randomUUID(); jobId = UUID.randomUUID(); cvId = UUID.randomUUID();
        owner = new CandidateOwner(profileId, userId, "Amina Zahra", "CANDIDATE");
        job = new ApplicationJob(jobId, UUID.randomUUID(), "Backend Engineer", "Atlas");
        cv = new ApplicationCv(cvId, profileId, "amina.pdf", "application/pdf", 321);
    }

    @Test
    void submissionLocksInDocumentedOrderAndPersistsExactCvWithInitialHistory() {
        when(jobs.lockEligibleForSubmission(jobId, NOW)).thenReturn(job);
        when(candidates.lockOwnedCandidate(userId, "CANDIDATE")).thenReturn(owner);
        when(cvs.lockOwnedAvailable(cvId, profileId)).thenReturn(cv);
        when(applications.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(history.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.submit(jobId, userId, "CANDIDATE",
                new SubmitApplicationRequest(cvId, "  I am interested.  "));

        assertThat(result.currentStatus()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(result.coverLetter()).isEqualTo("I am interested.");
        assertThat(result.cv().id()).isEqualTo(cvId);
        assertThat(result.cv().originalFilename()).isEqualTo("amina.pdf");
        assertThat(result.canWithdraw()).isTrue();
        InOrder order = inOrder(jobs, candidates, cvs, applications, history);
        order.verify(jobs).lockEligibleForSubmission(jobId, NOW);
        order.verify(candidates).lockOwnedCandidate(userId, "CANDIDATE");
        order.verify(cvs).lockOwnedAvailable(cvId, profileId);
        order.verify(applications).saveAndFlush(any(JobApplication.class));
        order.verify(history).saveAndFlush(any());
        var event = org.mockito.ArgumentCaptor.forClass(ApplicationSubmitted.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().applicationId()).isEqualTo(result.id());
        assertThat(event.getValue().candidateUserId()).isEqualTo(userId);
        assertThat(event.getValue().jobTitle()).isEqualTo("Backend Engineer");
    }

    @Test
    void duplicateSubmissionIsRejectedBeforeWriting() {
        when(jobs.lockEligibleForSubmission(jobId, NOW)).thenReturn(job);
        when(candidates.lockOwnedCandidate(userId, "CANDIDATE")).thenReturn(owner);
        when(cvs.lockOwnedAvailable(cvId, profileId)).thenReturn(cv);
        when(applications.existsByCandidateProfileIdAndJobIdAndCurrentStatusIn(eq(profileId), eq(jobId), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.submit(jobId, userId, "CANDIDATE",
                new SubmitApplicationRequest(cvId, null)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("DUPLICATE_APPLICATION"));
        verifyNoInteractions(history);
    }

    @Test
    void candidateDetailCannotReadAnotherCandidatesApplication() {
        UUID applicationId = UUID.randomUUID();
        when(candidates.requireOwnedCandidate(userId, "CANDIDATE")).thenReturn(owner);
        when(applications.findByIdAndCandidateProfileId(applicationId, profileId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(applicationId, userId, "CANDIDATE"))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("NOT_FOUND"));
        verifyNoInteractions(jobs, cvs);
    }

    @Test
    void candidateListPreservesRepositoryOrderAndPageMetadata() {
        JobApplication application = new JobApplication(profileId, jobId, cvId, null, NOW);
        CandidateApplicationQuery query = new CandidateApplicationQuery(Set.of(), null, null,
                "submittedAt", "desc", 0, 20);
        PageRequest pageable = PageRequest.of(0, 20);
        when(candidates.requireOwnedCandidate(userId, "CANDIDATE")).thenReturn(owner);
        when(applications.findCandidateIds(profileId, true, Set.of("__NO_STATUS_FILTER__"),
                null, null, "submittedAt", "desc", pageable))
                .thenReturn(new PageImpl<>(List.of(application.id().toString()), pageable, 1));
        when(applications.findAllByIds(List.of(application.id()))).thenReturn(List.of(application));
        when(jobs.findByIds(Set.of(jobId))).thenReturn(Map.of(jobId, job));

        var result = service.list(userId, "CANDIDATE", query);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.items()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(application.id());
            assertThat(item.job().company().name()).isEqualTo("Atlas");
        });
    }

    @Test
    void recruiterStatusUpdateRequiresCompanyMembershipAndAppendsActorHistory() {
        UUID applicationId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        JobApplication application = new JobApplication(profileId, jobId, cvId, null, NOW.minusSeconds(60));
        when(applications.findById(applicationId)).thenReturn(Optional.of(application));
        when(jobs.findByIds(Set.of(jobId))).thenReturn(Map.of(jobId, job));
        when(memberships.findByUserId(recruiterId)).thenReturn(Optional.of(new CompanyMembershipSnapshot(
                UUID.randomUUID(), job.companyId(), MembershipRole.RECRUITER, true, VerificationStatus.VERIFIED)));
        when(applications.lockById(applicationId)).thenReturn(Optional.of(application));
        when(applications.saveAndFlush(application)).thenReturn(application);
        when(history.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(cvs.findByIds(Set.of(cvId))).thenReturn(Map.of(cvId, cv));
        when(candidateProfiles.findById(profileId)).thenReturn(Optional.of(profile()));

        var result = service.updateStatus(applicationId, recruiterId, "RECRUITER",
                new UpdateStatusRequest(ApplicationStatus.UNDER_REVIEW, "  Candidate-safe note  ", 0L));

        assertThat(result.currentStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        var captor = org.mockito.ArgumentCaptor.forClass(ApplicationStatusHistory.class);
        verify(history).saveAndFlush(captor.capture());
        assertThat(captor.getValue().fromStatus()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(captor.getValue().toStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(captor.getValue().changedByUserId()).isEqualTo(recruiterId);
        assertThat(captor.getValue().note()).isEqualTo("Candidate-safe note");
        assertThat(captor.getValue().changedAt()).isEqualTo(NOW);
        var event = org.mockito.ArgumentCaptor.forClass(ApplicationStatusChanged.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().previousStatus()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(event.getValue().currentStatus()).isEqualTo(ApplicationStatus.UNDER_REVIEW);
        assertThat(event.getValue().candidateUserId()).isEqualTo(userId);
    }

    @Test
    void candidateWithdrawalIsScopedAndAppendsHistory() {
        UUID applicationId = UUID.randomUUID();
        JobApplication application = new JobApplication(profileId, jobId, cvId, null, NOW.minusSeconds(60));
        when(candidates.requireOwnedCandidate(userId, "CANDIDATE")).thenReturn(owner);
        when(applications.lockByIdAndCandidateProfileId(applicationId, profileId)).thenReturn(Optional.of(application));
        when(applications.saveAndFlush(application)).thenReturn(application);
        when(history.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(jobs.findByIds(Set.of(jobId))).thenReturn(Map.of(jobId, job));
        when(cvs.findByIds(Set.of(cvId))).thenReturn(Map.of(cvId, cv));

        var result = service.withdraw(applicationId, userId, "CANDIDATE", new WithdrawApplicationRequest(0L));

        assertThat(result.currentStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        var captor = org.mockito.ArgumentCaptor.forClass(ApplicationStatusHistory.class);
        verify(history).saveAndFlush(captor.capture());
        assertThat(captor.getValue().changedByUserId()).isEqualTo(userId);
        assertThat(captor.getValue().toStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(captor.getValue().changedAt()).isEqualTo(NOW);
        var event = org.mockito.ArgumentCaptor.forClass(ApplicationStatusChanged.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().currentStatus()).isEqualTo(ApplicationStatus.WITHDRAWN);
        assertThat(event.getValue().actorUserId()).isEqualTo(userId);
    }

    @Test
    void recruiterCreatesPrivateNoteForOwnCompanyApplication() {
        UUID applicationId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        JobApplication application = new JobApplication(profileId, jobId, cvId, null, NOW);
        allowMember(applicationId, application, recruiterId, MembershipRole.RECRUITER);
        when(notes.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(memberships.findActor(job.companyId(), recruiterId)).thenReturn(Optional.of(
                new CompanyMembershipReader.CompanyMemberActor(recruiterId, "Rachid Recruiter", MembershipRole.RECRUITER)));

        var result = service.createNote(applicationId, recruiterId, "RECRUITER",
                new CreateNoteRequest("  Strong Spring experience.  "));

        assertThat(result.content()).isEqualTo("Strong Spring experience.");
        assertThat(result.author().id()).isEqualTo(recruiterId);
        assertThat(result.canEdit()).isTrue();
    }

    @Test
    void recruiterCannotEditAnotherRecruitersNoteButCompanyAdminCan() {
        UUID applicationId = UUID.randomUUID();
        UUID authorId = UUID.randomUUID();
        UUID editorId = UUID.randomUUID();
        JobApplication application = new JobApplication(profileId, jobId, cvId, null, NOW);
        RecruiterNote note = new RecruiterNote(application, authorId, "Original", NOW.minusSeconds(60));
        allowMember(applicationId, application, editorId, MembershipRole.RECRUITER);
        when(notes.findByIdAndApplication_Id(note.id(), applicationId)).thenReturn(Optional.of(note));

        assertThatThrownBy(() -> service.updateNote(applicationId, note.id(), editorId, "RECRUITER",
                new UpdateNoteRequest("Changed", 0L)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("FORBIDDEN"));

        when(memberships.findByUserId(editorId)).thenReturn(Optional.of(new CompanyMembershipSnapshot(
                UUID.randomUUID(), job.companyId(), MembershipRole.COMPANY_ADMIN, true, VerificationStatus.VERIFIED)));
        when(notes.saveAndFlush(note)).thenReturn(note);
        when(memberships.findActor(job.companyId(), authorId)).thenReturn(Optional.of(
                new CompanyMembershipReader.CompanyMemberActor(authorId, "Note Author", MembershipRole.RECRUITER)));

        var result = service.updateNote(applicationId, note.id(), editorId, "COMPANY_ADMIN",
                new UpdateNoteRequest("Changed", 0L));

        assertThat(result.content()).isEqualTo("Changed");
        assertThat(result.canEdit()).isTrue();
    }

    @Test
    void unrelatedRecruiterCannotUpdateApplication() {
        UUID applicationId = UUID.randomUUID();
        UUID recruiterId = UUID.randomUUID();
        JobApplication application = new JobApplication(profileId, jobId, cvId, null, NOW);
        when(applications.findById(applicationId)).thenReturn(Optional.of(application));
        when(jobs.findByIds(Set.of(jobId))).thenReturn(Map.of(jobId, job));
        when(memberships.findByUserId(recruiterId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatus(applicationId, recruiterId, "RECRUITER",
                new UpdateStatusRequest(ApplicationStatus.UNDER_REVIEW, null, 0L)))
                .isInstanceOfSatisfying(ApiException.class,
                        exception -> assertThat(exception.code()).isEqualTo("NOT_FOUND"));
        verifyNoInteractions(history);
    }

    private CandidateMatchSource profile() {
        return new CandidateMatchSource(profileId, userId, "Amina Zahra", "Engineer", "Summary",
                "Rabat", "MA", null, null, null, true, 0, null,
                List.of(), List.of(), List.of(), List.of(), List.of(), Set.of(), List.of(), NOW);
    }

    private void allowMember(UUID applicationId, JobApplication application, UUID memberId, MembershipRole role) {
        when(applications.findById(applicationId)).thenReturn(Optional.of(application));
        when(jobs.findByIds(Set.of(jobId))).thenReturn(Map.of(jobId, job));
        when(memberships.findByUserId(memberId)).thenReturn(Optional.of(new CompanyMembershipSnapshot(
                UUID.randomUUID(), job.companyId(), role, true, VerificationStatus.VERIFIED)));
    }
}
