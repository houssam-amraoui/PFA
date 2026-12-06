package com.recruitai.interview.service;

import com.recruitai.application.api.ApplicationInterviewAccess;
import com.recruitai.application.api.ApplicationInterviewAccess.InterviewApplication;
import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.interview.api.CandidateResponse;
import com.recruitai.interview.api.InterviewScheduled;
import com.recruitai.interview.api.InterviewDashboardAccess;
import com.recruitai.interview.dto.InterviewDtos.*;
import com.recruitai.interview.entity.Interview;
import com.recruitai.interview.repository.InterviewRepository;
import com.recruitai.interview.service.InterviewInputValidator.InterviewCommand;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InterviewService implements InterviewDashboardAccess {
    private static final Set<ApplicationStatus> TERMINAL = Set.of(
            ApplicationStatus.ACCEPTED, ApplicationStatus.REJECTED, ApplicationStatus.WITHDRAWN);

    private final InterviewRepository interviews;
    private final ApplicationInterviewAccess applications;
    private final CompanyMembershipReader memberships;
    private final InterviewInputValidator validator;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public InterviewService(InterviewRepository interviews, ApplicationInterviewAccess applications,
            CompanyMembershipReader memberships, InterviewInputValidator validator,
            ApplicationEventPublisher events, Clock clock) {
        this.interviews = interviews;
        this.applications = applications;
        this.memberships = memberships;
        this.validator = validator;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public InterviewView schedule(UUID applicationId, UUID userId, String role,
            CreateInterviewRequest request) {
        Instant now = clock.instant();
        InterviewCommand command = validator.validate(request.scheduledAt(), request.timeZone(), request.mode(),
                request.locationOrUrl(), request.instructions(), now);
        InterviewApplication application = applications.schedule(applicationId, userId, role,
                request.applicationVersion(), now);
        Interview interview = interviews.saveAndFlush(new Interview(applicationId, userId,
                command.scheduledAt(), command.timeZone(), command.mode(), command.locationOrUrl(),
                command.instructions(), now));
        events.publishEvent(new InterviewScheduled(interview.id(), interview.id(), applicationId,
                application.candidateUserId(), application.jobId(), application.jobTitle(),
                application.companyId(), interview.scheduledAt(), now));
        return view(interview, application, role, now);
    }

    @Transactional(readOnly = true)
    public PageResponse<InterviewView> list(UUID userId, String role, InterviewQuery query) {
        boolean candidate = "CANDIDATE".equals(role);
        Set<String> responses = query.responses().stream().map(Enum::name).collect(Collectors.toSet());
        boolean responsesEmpty = responses.isEmpty();
        if (responsesEmpty) responses = Set.of("__NO_RESPONSE_FILTER__");
        Page<String> page;
        if (candidate) {
            UUID profileId = applications.requireCandidateProfileId(userId, role);
            page = interviews.findCandidateIds(profileId, query.applicationId(), query.jobId(),
                    responsesEmpty, responses, query.from(), query.to(), query.sortField(),
                    query.sortDirection(), PageRequest.of(query.page(), query.size()));
        } else {
            UUID companyId = requireCompany(userId, role);
            page = interviews.findCompanyIds(companyId, query.applicationId(), query.jobId(),
                    responsesEmpty, responses, query.from(), query.to(), query.sortField(),
                    query.sortDirection(), PageRequest.of(query.page(), query.size()));
        }
        List<Interview> ordered = ordered(page.getContent().stream().map(UUID::fromString).toList());
        Map<UUID, InterviewApplication> contexts = applications.findByIds(ordered.stream()
                .map(Interview::applicationId).collect(Collectors.toSet()));
        Instant now = clock.instant();
        List<InterviewView> items = ordered.stream().map(interview ->
                view(interview, required(contexts, interview.applicationId()), role, now)).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewDashboardAccess.Summary candidate(UUID userId, String role, Instant asOf, int limit) {
        UUID profileId = applications.requireCandidateProfileId(userId, role);
        return dashboard(interviews.findUpcomingCandidateIds(profileId, asOf, PageRequest.of(0, limit)), role, asOf);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewDashboardAccess.Summary company(UUID companyId, UUID userId, String role,
            Instant asOf, int limit) {
        if (!requireCompany(userId, role).equals(companyId)) throw notFound();
        return dashboard(interviews.findUpcomingCompanyIds(companyId, asOf, PageRequest.of(0, limit)), role, asOf);
    }

    @Transactional(readOnly = true)
    public InterviewView get(UUID interviewId, UUID userId, String role) {
        Interview interview = interviews.findById(interviewId).orElseThrow(InterviewService::notFound);
        InterviewApplication application = candidateRole(role)
                ? applications.requireForCandidate(interview.applicationId(), userId, role)
                : applications.requireForRecruiter(interview.applicationId(), userId, role);
        return view(interview, application, role, clock.instant());
    }

    @Transactional
    public InterviewView update(UUID interviewId, UUID userId, String role,
            UpdateInterviewRequest request) {
        Instant now = clock.instant();
        InterviewCommand command = validator.validate(request.scheduledAt(), request.timeZone(), request.mode(),
                request.locationOrUrl(), request.instructions(), now);
        Interview visible = interviews.findById(interviewId).orElseThrow(InterviewService::notFound);
        InterviewApplication application = applications.lockForRecruiter(
                visible.applicationId(), userId, role);
        requireNonterminal(application);
        Interview interview = interviews.lockById(interviewId).orElseThrow(InterviewService::notFound);
        if (!interview.applicationId().equals(application.id())) throw notFound();
        if (interview.version() != request.version()) throw versionConflict();
        if (!interview.scheduledAt().isAfter(now)) throw started();
        interview.update(command.scheduledAt(), command.timeZone(), command.mode(),
                command.locationOrUrl(), command.instructions(), now);
        interviews.saveAndFlush(interview);
        return view(interview, application, role, now);
    }

    @Transactional
    public InterviewView respond(UUID interviewId, UUID userId, String role, RespondRequest request) {
        if (request.response() == CandidateResponse.PENDING)
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Response must be ACCEPTED or DECLINED.");
        Instant now = clock.instant();
        Interview visible = interviews.findById(interviewId).orElseThrow(InterviewService::notFound);
        InterviewApplication application = applications.lockForCandidate(
                visible.applicationId(), userId, role);
        requireNonterminal(application);
        Interview interview = interviews.lockById(interviewId).orElseThrow(InterviewService::notFound);
        if (!interview.applicationId().equals(application.id())) throw notFound();
        if (!interview.scheduledAt().isAfter(now)) throw started();

        long expected = request.version();
        if (interview.version() != expected) {
            if (interview.version() == expected + 1
                    && interview.candidateResponse() == request.response()
                    && Long.valueOf(expected).equals(interview.responseRequestVersion()))
                return view(interview, application, role, now);
            throw versionConflict();
        }
        if (interview.candidateResponse() == request.response())
            return view(interview, application, role, now);
        if (interview.candidateResponse() != CandidateResponse.PENDING) throw responseRecorded();
        interview.respond(request.response(), expected, now);
        interviews.saveAndFlush(interview);
        return view(interview, application, role, now);
    }

    private UUID requireCompany(UUID userId, String role) {
        if (!("RECRUITER".equals(role) || "COMPANY_ADMIN".equals(role))) throw notFound();
        var membership = memberships.findByUserId(userId).orElseThrow(InterviewService::notFound);
        if (!membership.active() || !membership.role().name().equals(role)) throw notFound();
        return membership.companyId();
    }

    private List<Interview> ordered(List<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        Map<UUID, Interview> values = interviews.findAllByIds(ids).stream()
                .collect(Collectors.toMap(Interview::id, Function.identity()));
        return ids.stream().map(values::get).toList();
    }

    private InterviewDashboardAccess.Summary dashboard(Page<String> page, String role, Instant asOf) {
        List<Interview> ordered = ordered(page.getContent().stream().map(UUID::fromString).toList());
        Map<UUID, InterviewApplication> contexts = applications.findByIds(ordered.stream()
                .map(Interview::applicationId).collect(Collectors.toSet()));
        List<InterviewDashboardAccess.UpcomingInterview> values = ordered.stream()
                .map(interview -> dashboardView(view(interview,
                        required(contexts, interview.applicationId()), role, asOf))).toList();
        return new InterviewDashboardAccess.Summary(page.getTotalElements(), values);
    }

    private static InterviewDashboardAccess.UpcomingInterview dashboardView(InterviewView value) {
        return new InterviewDashboardAccess.UpcomingInterview(value.id(), value.version(), value.applicationId(),
                value.scheduledAt(), value.timeZone(), value.mode(), value.locationOrUrl(), value.instructions(),
                new InterviewDashboardAccess.DashboardJob(value.job().id(), value.job().title()),
                new InterviewDashboardAccess.DashboardCompany(value.company().id(), value.company().name()),
                new InterviewDashboardAccess.DashboardCandidate(value.candidate().id(), value.candidate().displayName()),
                value.candidateResponse(), value.createdAt(), value.updatedAt(), value.canRespond(), value.canEdit());
    }

    private static InterviewView view(Interview interview, InterviewApplication application,
            String role, Instant now) {
        boolean terminal = TERMINAL.contains(application.status());
        boolean future = interview.scheduledAt().isAfter(now);
        boolean candidate = candidateRole(role);
        return new InterviewView(interview.id(), interview.version(), interview.applicationId(),
                interview.scheduledAt(), interview.timeZone(), interview.mode(), interview.locationOrUrl(),
                interview.instructions(), new JobCard(application.jobId(), application.jobTitle()),
                new CompanyCard(application.companyId(), application.companyName()),
                new CandidateCard(application.candidateProfileId(), application.candidateDisplayName()),
                interview.candidateResponse(), interview.createdAt(), interview.updatedAt(),
                candidate && future && !terminal && interview.candidateResponse() == CandidateResponse.PENDING,
                !candidate && future && !terminal);
    }

    private static boolean candidateRole(String role) { return "CANDIDATE".equals(role); }

    private static void requireNonterminal(InterviewApplication application) {
        if (TERMINAL.contains(application.status()))
            throw new ApiException(HttpStatus.CONFLICT, "APPLICATION_TERMINAL",
                    "The application is in a terminal state.");
    }

    private static <T> T required(Map<UUID, T> values, UUID id) {
        T value = values.get(id);
        if (value == null) throw new IllegalStateException("Interview references missing application");
        return value;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Interview was not found.");
    }
    private static ApiException versionConflict() {
        return new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                "The interview changed. Refresh before retrying.");
    }
    private static ApiException started() {
        return new ApiException(HttpStatus.CONFLICT, "INTERVIEW_STARTED",
                "The interview has already started.");
    }
    private static ApiException responseRecorded() {
        return new ApiException(HttpStatus.CONFLICT, "RESPONSE_ALREADY_RECORDED",
                "A candidate response has already been recorded.");
    }
}
