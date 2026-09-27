package com.recruitai.interview;

import com.recruitai.application.api.ApplicationInterviewAccess;
import com.recruitai.application.api.ApplicationInterviewAccess.InterviewApplication;
import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.interview.api.CandidateResponse;
import com.recruitai.interview.api.InterviewMode;
import com.recruitai.interview.api.InterviewScheduled;
import com.recruitai.interview.dto.InterviewDtos.CreateInterviewRequest;
import com.recruitai.interview.dto.InterviewDtos.RespondRequest;
import com.recruitai.interview.entity.Interview;
import com.recruitai.interview.repository.InterviewRepository;
import com.recruitai.interview.service.InterviewInputValidator;
import com.recruitai.interview.service.InterviewService;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InterviewServiceTest {
    private static final Instant NOW = Instant.parse("2026-09-26T08:00:00Z");
    @Mock InterviewRepository interviews;
    @Mock ApplicationInterviewAccess applications;
    @Mock CompanyMembershipReader memberships;
    @Mock ApplicationEventPublisher events;
    private InterviewService service;
    private UUID applicationId;
    private UUID candidateUserId;
    private UUID actorUserId;
    private InterviewApplication application;

    @BeforeEach
    void setUp() {
        service = new InterviewService(interviews, applications, memberships,
                new InterviewInputValidator(), events, Clock.fixed(NOW, ZoneOffset.UTC));
        applicationId = UUID.randomUUID();
        candidateUserId = UUID.randomUUID();
        actorUserId = UUID.randomUUID();
        application = new InterviewApplication(applicationId, 1, ApplicationStatus.INTERVIEW,
                UUID.randomUUID(), candidateUserId, "Amina Candidate", UUID.randomUUID(),
                "Backend Engineer", UUID.randomUUID(), "Atlas Labs");
    }

    @Test
    void schedulingPublishesEventWithCandidateAndJobContext() {
        when(applications.schedule(applicationId, actorUserId, "RECRUITER", 0, NOW))
                .thenReturn(application);
        when(interviews.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.schedule(applicationId, actorUserId, "RECRUITER",
                new CreateInterviewRequest(OffsetDateTime.parse("2026-10-01T10:00:00+01:00"),
                        "Africa/Casablanca", InterviewMode.VIDEO, "https://meet.example.com/abc",
                        "Portfolio ready", 0L));

        assertThat(result.candidateResponse()).isEqualTo(CandidateResponse.PENDING);
        assertThat(result.job().title()).isEqualTo("Backend Engineer");
        ArgumentCaptor<InterviewScheduled> event = ArgumentCaptor.forClass(InterviewScheduled.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().candidateUserId()).isEqualTo(candidateUserId);
        assertThat(event.getValue().interviewId()).isEqualTo(result.id());
    }

    @Test
    void exactSameResponseRetryFromPriorVersionIsIdempotent() {
        Interview interview = new Interview(applicationId, actorUserId, NOW.plusSeconds(7200),
                "UTC", InterviewMode.PHONE, "Call details", null, NOW.minusSeconds(60));
        interview.respond(CandidateResponse.ACCEPTED, 0, NOW.minusSeconds(30));
        ReflectionTestUtils.setField(interview, "version", 1L);
        when(interviews.findById(interview.id())).thenReturn(Optional.of(interview));
        when(applications.lockForCandidate(applicationId, candidateUserId, "CANDIDATE"))
                .thenReturn(application);
        when(interviews.lockById(interview.id())).thenReturn(Optional.of(interview));

        var result = service.respond(interview.id(), candidateUserId, "CANDIDATE",
                new RespondRequest(CandidateResponse.ACCEPTED, 0L));

        assertThat(result.candidateResponse()).isEqualTo(CandidateResponse.ACCEPTED);
        verify(interviews, never()).saveAndFlush(any());
    }
}
