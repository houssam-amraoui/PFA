package com.recruitai.job;

import com.recruitai.candidate.api.CandidateVocabulary;
import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.VocabularyEntry;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.company.api.CompanyDirectory;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanyMembershipSnapshot;
import com.recruitai.company.api.CompanySummary;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobChangeType;
import com.recruitai.job.api.JobChanged;
import com.recruitai.job.api.JobStatus;
import com.recruitai.job.api.JobModerationAction;
import com.recruitai.job.dto.JobDtos.CreateJobRequest;
import com.recruitai.job.dto.JobDtos.JobLanguageInput;
import com.recruitai.job.dto.JobDtos.JobSkillInput;
import com.recruitai.job.entity.Job;
import com.recruitai.job.repository.JobRepository;
import com.recruitai.job.service.JobInputValidator;
import com.recruitai.job.service.JobService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-24T12:00:00Z");
    @Mock JobRepository jobs;
    @Mock CompanyMembershipReader memberships;
    @Mock CompanyDirectory companies;
    @Mock CandidateVocabulary vocabulary;
    @Mock ApplicationEventPublisher events;
    private JobService service;
    private UUID userId;
    private UUID companyId;
    private CompanySummary company;

    @BeforeEach
    void setUp() {
        service = new JobService(jobs, memberships, companies, vocabulary,
                new JobInputValidator(Clock.fixed(NOW, ZoneOffset.UTC)), events,
                Clock.fixed(NOW, ZoneOffset.UTC));
        userId = UUID.randomUUID();
        companyId = UUID.randomUUID();
        company = new CompanySummary(companyId, "Atlas", null, VerificationStatus.VERIFIED);
        lenient().when(vocabulary.findSkills(any())).thenReturn(Map.of());
        lenient().when(vocabulary.findLanguages(any())).thenReturn(Map.of());
    }

    @Test
    void createsDraftForAuthenticatedMembershipAndPublishesCreatedEvent() {
        when(memberships.findByUserId(userId)).thenReturn(Optional.of(membership(companyId)));
        when(companies.findById(companyId)).thenReturn(Optional.of(company));
        when(jobs.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.create(userId, "RECRUITER", draft());

        assertThat(result.status()).isEqualTo(JobStatus.DRAFT);
        assertThat(result.company().id()).isEqualTo(companyId);
        assertThat(result.allowedActions()).containsExactlyInAnyOrder(
                com.recruitai.job.api.JobAction.EDIT,
                com.recruitai.job.api.JobAction.PUBLISH,
                com.recruitai.job.api.JobAction.ARCHIVE);
        ArgumentCaptor<JobChanged> event = ArgumentCaptor.forClass(JobChanged.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().changeType()).isEqualTo(JobChangeType.CREATED);
    }

    @Test
    void publishesOnlyAfterCompanyLockAndVerification() {
        Job job = completeJob(companyId);
        when(memberships.findByUserId(userId)).thenReturn(Optional.of(membership(companyId)));
        when(jobs.findCompanyIdById(job.id())).thenReturn(Optional.of(companyId));
        when(companies.lockById(companyId)).thenReturn(Optional.of(company));
        when(jobs.lockById(job.id())).thenReturn(Optional.of(job));
        when(jobs.saveAndFlush(job)).thenReturn(job);

        var result = service.publish(job.id(), userId, "RECRUITER", 0);

        assertThat(result.status()).isEqualTo(JobStatus.PUBLISHED);
        verify(companies).lockById(companyId);
        ArgumentCaptor<JobChanged> event = ArgumentCaptor.forClass(JobChanged.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().changeType()).isEqualTo(JobChangeType.PUBLISHED);
    }

    @Test
    void hidesCrossCompanyManagedJobsAsNotFound() {
        UUID otherCompany = UUID.randomUUID();
        Job job = completeJob(otherCompany);
        when(memberships.findByUserId(userId)).thenReturn(Optional.of(membership(companyId)));
        when(jobs.lockById(job.id())).thenReturn(Optional.of(job));

        assertThatThrownBy(() -> service.close(job.id(), userId, "RECRUITER", 0))
                .isInstanceOf(com.recruitai.common.exception.ApiException.class)
                .satisfies(error -> assertThat(((com.recruitai.common.exception.ApiException) error).status().value())
                        .isEqualTo(404));
    }

    @Test
    void platformModerationClosesPublishedJobAndStoresReason() {
        UUID actorId = UUID.randomUUID();
        Job job = completeJob(companyId);
        job.publish(NOW);
        when(jobs.lockById(job.id())).thenReturn(Optional.of(job));
        when(jobs.saveAndFlush(job)).thenReturn(job);
        when(companies.findById(companyId)).thenReturn(Optional.of(company));

        var result = service.moderate(job.id(), actorId, JobModerationAction.CLOSE,
                "policy violation", 0);

        assertThat(result.previousStatus()).isEqualTo(JobStatus.PUBLISHED);
        assertThat(result.job().status()).isEqualTo(JobStatus.CLOSED);
        assertThat(result.job().moderation().lastAction()).isEqualTo(JobModerationAction.CLOSE);
        assertThat(result.job().moderation().reason()).isEqualTo("policy violation");
        verify(jobs).saveAndFlush(job);
    }

    private CompanyMembershipSnapshot membership(UUID company) {
        return new CompanyMembershipSnapshot(UUID.randomUUID(), company,
                MembershipRole.RECRUITER, true, VerificationStatus.VERIFIED);
    }

    private static CreateJobRequest draft() {
        return new CreateJobRequest("Backend Engineer", null, null, null,
                null, null, null, null, null,
                List.<JobSkillInput>of(), List.<JobLanguageInput>of());
    }

    private Job completeJob(UUID company) {
        Job job = new Job(company, userId, "Backend Engineer", NOW);
        job.updateContent("Backend Engineer", "Build services", "Casablanca", "MA",
                WorkMode.HYBRID, ContractType.FULL_TIME, null, null,
                NOW.plusSeconds(86_400), NOW);
        return job;
    }
}
