package com.recruitai.application.service;

import com.recruitai.application.api.ApplicationStatus;
import com.recruitai.application.api.ApplicationStatusChanged;
import com.recruitai.application.api.ApplicationSubmitted;
import com.recruitai.application.api.ApplicationDashboardAccess;
import com.recruitai.application.api.ApplicationAdministration;
import com.recruitai.application.dto.ApplicationDtos.*;
import com.recruitai.application.entity.ApplicationStatusHistory;
import com.recruitai.application.entity.JobApplication;
import com.recruitai.application.entity.RecruiterNote;
import com.recruitai.application.repository.ApplicationStatusHistoryRepository;
import com.recruitai.application.repository.JobApplicationRepository;
import com.recruitai.application.repository.RecruiterNoteRepository;
import com.recruitai.candidate.api.CandidateApplicationAccess;
import com.recruitai.candidate.api.CandidateApplicationAccess.CandidateOwner;
import com.recruitai.candidate.api.CandidateMatchingAccess;
import com.recruitai.candidate.api.CandidateMatchingAccess.CandidateMatchSource;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanyMembershipSnapshot;
import com.recruitai.company.api.MembershipRole;
import com.recruitai.cv.api.CvApplicationAccess;
import com.recruitai.cv.api.CvApplicationAccess.ApplicationCv;
import com.recruitai.job.api.JobApplicationAccess;
import com.recruitai.job.api.JobApplicationAccess.ApplicationJob;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.EnumMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicationService implements ApplicationDashboardAccess, ApplicationAdministration {
    private static final Set<ApplicationStatus> BLOCKING_STATUSES = EnumSet.of(
            ApplicationStatus.SUBMITTED, ApplicationStatus.UNDER_REVIEW,
            ApplicationStatus.SHORTLISTED, ApplicationStatus.INTERVIEW, ApplicationStatus.ACCEPTED);

    private final JobApplicationRepository applications;
    private final ApplicationStatusHistoryRepository history;
    private final RecruiterNoteRepository notes;
    private final CandidateApplicationAccess candidates;
    private final CandidateMatchingAccess candidateProfiles;
    private final CompanyMembershipReader memberships;
    private final JobApplicationAccess jobs;
    private final CvApplicationAccess cvs;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ApplicationService(JobApplicationRepository applications,
            ApplicationStatusHistoryRepository history, RecruiterNoteRepository notes,
            CandidateApplicationAccess candidates,
            CandidateMatchingAccess candidateProfiles, CompanyMembershipReader memberships,
            JobApplicationAccess jobs, CvApplicationAccess cvs, ApplicationEventPublisher events, Clock clock) {
        this.applications = applications;
        this.history = history;
        this.notes = notes;
        this.candidates = candidates;
        this.candidateProfiles = candidateProfiles;
        this.memberships = memberships;
        this.jobs = jobs;
        this.cvs = cvs;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public CandidateApplication submit(UUID jobId, UUID userId, String role,
            SubmitApplicationRequest request) {
        Instant now = clock.instant();
        ApplicationJob job = jobs.lockEligibleForSubmission(jobId, now);
        CandidateOwner candidate = candidates.lockOwnedCandidate(userId, role);
        ApplicationCv cv = cvs.lockOwnedAvailable(request.cvId(), candidate.profileId());
        if (applications.existsByCandidateProfileIdAndJobIdAndCurrentStatusIn(
                candidate.profileId(), jobId, BLOCKING_STATUSES)) throw duplicate();

        JobApplication application = new JobApplication(candidate.profileId(), jobId, cv.id(),
                optional(request.coverLetter()), now);
        try {
            application = applications.saveAndFlush(application);
            ApplicationStatusHistory initial = history.saveAndFlush(new ApplicationStatusHistory(application, null,
                    ApplicationStatus.SUBMITTED, candidate.userId(), null, now));
            events.publishEvent(new ApplicationSubmitted(initial.id(), application.id(), candidate.profileId(),
                    candidate.userId(), candidate.displayName(), job.id(), job.title(), job.companyId(), now));
        } catch (DataIntegrityViolationException exception) {
            throw duplicate();
        }
        return detail(application, job, cv);
    }

    @Transactional(readOnly = true)
    public PageResponse<ApplicationCard> list(UUID userId, String role, CandidateApplicationQuery query) {
        CandidateOwner candidate = candidates.requireOwnedCandidate(userId, role);
        Set<String> statuses = query.statuses().stream().map(Enum::name).collect(Collectors.toSet());
        boolean statusesEmpty = statuses.isEmpty();
        if (statusesEmpty) statuses = Set.of("__NO_STATUS_FILTER__");
        Page<String> page = applications.findCandidateIds(candidate.profileId(), statusesEmpty, statuses,
                query.jobId(), query.q(), query.sortField(), query.sortDirection(),
                PageRequest.of(query.page(), query.size()));
        List<JobApplication> ordered = ordered(page.getContent().stream().map(UUID::fromString).toList());
        Map<UUID, ApplicationJob> jobMap = jobs.findByIds(ordered.stream()
                .map(JobApplication::jobId).collect(Collectors.toSet()));
        List<ApplicationCard> items = ordered.stream().map(application ->
                card(application, required(jobMap, application.jobId()))).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationDashboardAccess.CandidateSummary candidate(UUID userId, String role, int limit) {
        CandidateOwner candidate = candidates.requireOwnedCandidate(userId, role);
        PageResponse<ApplicationCard> recent = list(userId, role,
                new CandidateApplicationQuery(Set.of(), null, null, "submittedAt", "desc", 0, limit));
        Map<ApplicationStatus, Long> counts = counts(
                applications.countByCandidateAndStatus(candidate.profileId()));
        return new ApplicationDashboardAccess.CandidateSummary(recent.totalElements(), counts,
                recent.items().stream().map(ApplicationService::dashboardCard).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationDashboardAccess.CompanySummary company(UUID companyId, UUID userId, String role, int limit) {
        PageResponse<RecruiterApplicationCard> recent = listCompany(companyId, userId, role,
                new RecruiterApplicationQuery(Set.of(), null, null, "submittedAt", "desc", 0, limit));
        Map<ApplicationStatus, Long> counts = counts(applications.countByCompanyAndStatus(companyId));
        return new ApplicationDashboardAccess.CompanySummary(recent.totalElements(),
                counts.get(ApplicationStatus.SUBMITTED), counts,
                recent.items().stream().map(ApplicationService::dashboardRecruiterCard).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ApplicationAdministration.Counts counts() {
        Map<ApplicationStatus, Long> values = counts(applications.countByStatus());
        return new ApplicationAdministration.Counts(applications.count(), values);
    }

    @Transactional(readOnly = true)
    public CandidateApplication get(UUID applicationId, UUID userId, String role) {
        if (!"CANDIDATE".equals(role)) throw notFound();
        CandidateOwner candidate = candidates.requireOwnedCandidate(userId, role);
        JobApplication application = applications.findByIdAndCandidateProfileId(applicationId, candidate.profileId())
                .orElseThrow(ApplicationService::notFound);
        ApplicationJob job = required(jobs.findByIds(Set.of(application.jobId())), application.jobId());
        ApplicationCv cv = required(cvs.findByIds(Set.of(application.cvDocumentId())), application.cvDocumentId());
        return detail(application, job, cv);
    }

    @Transactional(readOnly = true)
    public RecruiterApplication getForRecruiter(UUID applicationId, UUID userId, String role) {
        JobApplication application = applications.findById(applicationId).orElseThrow(ApplicationService::notFound);
        ApplicationJob job = required(jobs.findByIds(Set.of(application.jobId())), application.jobId());
        requireMember(job.companyId(), userId, role);
        return recruiterDetail(application, job, cv(application), profile(application));
    }

    @Transactional
    public RecruiterApplication updateStatus(UUID applicationId, UUID userId, String role,
            UpdateStatusRequest request) {
        JobApplication visible = applications.findById(applicationId).orElseThrow(ApplicationService::notFound);
        ApplicationJob job = required(jobs.findByIds(Set.of(visible.jobId())), visible.jobId());
        requireMember(job.companyId(), userId, role);
        JobApplication application = applications.lockById(applicationId).orElseThrow(ApplicationService::notFound);
        if (!application.jobId().equals(job.id())) throw notFound();
        requireVersion(application, request.version());
        ApplicationStatus previous = application.currentStatus();
        Instant now = clock.instant();
        application.transitionByRecruiter(request.status(), now);
        applications.saveAndFlush(application);
        ApplicationStatusHistory change = history.saveAndFlush(new ApplicationStatusHistory(application, previous,
                request.status(), userId, optional(request.note()), now));
        CandidateMatchSource candidate = profile(application);
        events.publishEvent(statusChanged(change.id(), application, candidate.userId(), job,
                previous, request.status(), userId, now));
        return recruiterDetail(application, job, cv(application), candidate);
    }

    @Transactional
    public CandidateApplication withdraw(UUID applicationId, UUID userId, String role,
            WithdrawApplicationRequest request) {
        CandidateOwner candidate = candidates.requireOwnedCandidate(userId, role);
        JobApplication application = applications.lockByIdAndCandidateProfileId(applicationId, candidate.profileId())
                .orElseThrow(ApplicationService::notFound);
        requireVersion(application, request.version());
        ApplicationStatus previous = application.currentStatus();
        Instant now = clock.instant();
        application.withdraw(now);
        applications.saveAndFlush(application);
        ApplicationStatusHistory change = history.saveAndFlush(new ApplicationStatusHistory(application, previous,
                ApplicationStatus.WITHDRAWN, candidate.userId(), null, now));
        ApplicationJob job = required(jobs.findByIds(Set.of(application.jobId())), application.jobId());
        events.publishEvent(statusChanged(change.id(), application, candidate.userId(), job,
                previous, ApplicationStatus.WITHDRAWN, candidate.userId(), now));
        return detail(application, job, cv(application));
    }

    @Transactional(readOnly = true)
    public PageResponse<NoteView> listNotes(UUID applicationId, UUID userId, String role,
            ApplicationQueryParser.NoteQuery query) {
        NoteAccess access = noteAccess(applicationId, userId, role);
        Sort.Direction direction = "asc".equals(query.sortDirection())
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(direction, query.sortField()).and(Sort.by(Sort.Direction.ASC, "id"));
        Page<RecruiterNote> page = notes.findByApplication_Id(applicationId,
                PageRequest.of(query.page(), query.size(), sort));
        List<NoteView> items = page.stream().map(note -> noteView(note, access)).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Transactional
    public NoteView createNote(UUID applicationId, UUID userId, String role, CreateNoteRequest request) {
        NoteAccess access = noteAccess(applicationId, userId, role);
        RecruiterNote note = notes.saveAndFlush(new RecruiterNote(access.application(), userId,
                request.content(), clock.instant()));
        return noteView(note, access);
    }

    @Transactional(readOnly = true)
    public NoteView getNote(UUID applicationId, UUID noteId, UUID userId, String role) {
        NoteAccess access = noteAccess(applicationId, userId, role);
        RecruiterNote note = notes.findByIdAndApplication_Id(noteId, applicationId)
                .orElseThrow(ApplicationService::noteNotFound);
        return noteView(note, access);
    }

    @Transactional
    public NoteView updateNote(UUID applicationId, UUID noteId, UUID userId, String role,
            UpdateNoteRequest request) {
        NoteAccess access = noteAccess(applicationId, userId, role);
        RecruiterNote note = notes.findByIdAndApplication_Id(noteId, applicationId)
                .orElseThrow(ApplicationService::noteNotFound);
        if (!note.authorUserId().equals(userId) && access.membership().role() != MembershipRole.COMPANY_ADMIN)
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN",
                    "Only the note author or a company administrator may edit it.");
        if (note.version() != request.version())
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                    "The recruiter note changed. Refresh before retrying.");
        note.updateContent(request.content(), clock.instant());
        note = notes.saveAndFlush(note);
        return noteView(note, access);
    }

    @Transactional(readOnly = true)
    public PageResponse<RecruiterApplicationCard> listCompany(UUID companyId, UUID userId, String role,
            RecruiterApplicationQuery query) {
        requireMember(companyId, userId, role);
        Set<String> statuses = query.statuses().stream().map(Enum::name).collect(Collectors.toSet());
        boolean statusesEmpty = statuses.isEmpty();
        if (statusesEmpty) statuses = Set.of("__NO_STATUS_FILTER__");
        Page<String> page = applications.findCompanyIds(companyId, statusesEmpty, statuses,
                query.jobId(), query.q(), query.sortField(), query.sortDirection(),
                PageRequest.of(query.page(), query.size()));
        List<JobApplication> ordered = ordered(page.getContent().stream().map(UUID::fromString).toList());
        Map<UUID, ApplicationJob> jobMap = jobs.findByIds(ordered.stream()
                .map(JobApplication::jobId).collect(Collectors.toSet()));
        List<RecruiterApplicationCard> items = ordered.stream().map(application -> {
            ApplicationJob job = required(jobMap, application.jobId());
            if (!job.companyId().equals(companyId)) throw new IllegalStateException("Company application scope changed");
            CandidateMatchSource profile = profile(application);
            return recruiterCard(application, job, profile);
        }).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Transactional(readOnly = true)
    public PageResponse<HistoryEntry> history(UUID applicationId, UUID userId, String role,
            ApplicationQueryParser.HistoryQuery query) {
        JobApplication application;
        CandidateMatchSource candidateProfile;
        if ("CANDIDATE".equals(role)) {
            CandidateOwner candidate = candidates.requireOwnedCandidate(userId, role);
            application = applications.findByIdAndCandidateProfileId(applicationId, candidate.profileId())
                    .orElseThrow(ApplicationService::notFound);
            candidateProfile = profile(application);
        } else {
            application = applications.findById(applicationId).orElseThrow(ApplicationService::notFound);
            ApplicationJob job = required(jobs.findByIds(Set.of(application.jobId())), application.jobId());
            requireMember(job.companyId(), userId, role);
            candidateProfile = profile(application);
        }
        ApplicationJob applicationJob = required(jobs.findByIds(Set.of(application.jobId())), application.jobId());
        Sort sort = Sort.by("asc".equals(query.sortDirection()) ? Sort.Direction.ASC : Sort.Direction.DESC,
                "changedAt").and(Sort.by(Sort.Direction.ASC, "id"));
        Page<ApplicationStatusHistory> page = history.findByApplication_Id(application.id(),
                PageRequest.of(query.page(), query.size(), sort));
        List<HistoryEntry> items = page.stream().map(entry -> new HistoryEntry(entry.id(),
                entry.fromStatus(), entry.toStatus(), actor(entry.changedByUserId(), candidateProfile, applicationJob),
                entry.note(), entry.changedAt())).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    private List<JobApplication> ordered(List<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        Map<UUID, JobApplication> byId = applications.findAllByIds(ids).stream()
                .collect(Collectors.toMap(JobApplication::id, Function.identity()));
        return ids.stream().map(byId::get).map(ApplicationService::required).toList();
    }

    private static CandidateApplication detail(JobApplication application, ApplicationJob job, ApplicationCv cv) {
        ApplicationCard card = card(application, job);
        return new CandidateApplication(card.id(), card.version(), card.job(), card.currentStatus(),
                card.submittedAt(), card.updatedAt(), application.coverLetter(),
                new SubmittedCv(cv.id(), cv.originalFilename(), cv.mimeType(), cv.sizeBytes()),
                ApplicationTransitions.canWithdraw(application.currentStatus()));
    }

    private RecruiterApplication recruiterDetail(JobApplication application, ApplicationJob job,
            ApplicationCv cv, CandidateMatchSource profile) {
        RecruiterApplicationCard card = recruiterCard(application, job, profile);
        List<ApplicationStatus> transitions = ApplicationTransitions.recruiterTransitions(application.currentStatus())
                .stream().sorted().toList();
        return new RecruiterApplication(card.id(), card.version(), card.job(), card.currentStatus(),
                card.submittedAt(), card.updatedAt(), card.candidate(), application.coverLetter(),
                new SubmittedCv(cv.id(), cv.originalFilename(), cv.mimeType(), cv.sizeBytes()),
                professional(profile), transitions,
                application.currentStatus() == ApplicationStatus.SHORTLISTED
                        || application.currentStatus() == ApplicationStatus.INTERVIEW);
    }

    private static RecruiterApplicationCard recruiterCard(JobApplication application,
            ApplicationJob job, CandidateMatchSource profile) {
        ApplicationCard card = card(application, job);
        return new RecruiterApplicationCard(card.id(), card.version(), card.job(), card.currentStatus(),
                card.submittedAt(), card.updatedAt(), new CandidateCard(profile.id(), profile.displayName()));
    }

    private static ApplicationDashboardAccess.CandidateApplicationPreview dashboardCard(ApplicationCard value) {
        return new ApplicationDashboardAccess.CandidateApplicationPreview(value.id(), value.version(), dashboardJob(value.job()),
                value.currentStatus(), value.submittedAt(), value.updatedAt());
    }

    private static ApplicationDashboardAccess.CompanyApplicationPreview dashboardRecruiterCard(
            RecruiterApplicationCard value) {
        return new ApplicationDashboardAccess.CompanyApplicationPreview(value.id(), value.version(),
                dashboardJob(value.job()), value.currentStatus(), value.submittedAt(), value.updatedAt(),
                new ApplicationDashboardAccess.DashboardCandidate(value.candidate().id(), value.candidate().displayName()));
    }

    private static ApplicationDashboardAccess.DashboardJob dashboardJob(JobCard value) {
        return new ApplicationDashboardAccess.DashboardJob(value.id(), value.title(),
                new ApplicationDashboardAccess.DashboardCompany(value.company().id(), value.company().name()));
    }

    private static Map<ApplicationStatus, Long> counts(List<JobApplicationRepository.StatusCount> values) {
        EnumMap<ApplicationStatus, Long> counts = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus status : ApplicationStatus.values()) counts.put(status, 0L);
        for (JobApplicationRepository.StatusCount value : values)
            counts.put(ApplicationStatus.valueOf(value.getStatus()), value.getTotal());
        return Map.copyOf(counts);
    }

    private static ProfessionalDiscovery professional(CandidateMatchSource profile) {
        ProfessionalView professional = new ProfessionalView(profile.headline(), profile.summary(),
                profile.totalExperienceYears(), profile.educationLevel(),
                profile.skills().stream().map(value -> new ProfessionalSkill(value.id(), value.name(),
                        value.proficiencyLevel(), value.yearsOfExperience(), value.source())).toList(),
                profile.experiences().stream().map(value -> new ProfessionalExperience(value.id(), value.jobTitle(),
                        value.companyName(), value.startDate(), value.endDate(), value.current(), value.description())).toList(),
                profile.education().stream().map(value -> new ProfessionalEducation(value.id(), value.degree(),
                        value.fieldOfStudy(), value.institution(), value.level(), value.startDate(), value.endDate())).toList(),
                profile.certifications().stream().map(value -> new ProfessionalCertification(value.id(), value.name(),
                        value.issuer(), value.issueDate(), value.expirationDate(), value.credentialUrl())).toList(),
                profile.languages().stream().map(value -> new ProfessionalLanguage(value.id(), value.name(), value.level())).toList());
        return new ProfessionalDiscovery(profile.id(), profile.displayName(), profile.city(), profile.country(), professional);
    }

    private Actor actor(UUID actorId, CandidateMatchSource candidate, ApplicationJob job) {
        if (actorId.equals(candidate.userId())) return new Actor(candidate.displayName(), "CANDIDATE");
        return memberships.findActor(job.companyId(), actorId)
                .map(actor -> new Actor(actor.displayName(), actor.role().name()))
                .orElseThrow(() -> new IllegalStateException("Application history actor is unavailable"));
    }

    private CandidateMatchSource profile(JobApplication application) {
        return candidateProfiles.findById(application.candidateProfileId())
                .orElseThrow(() -> new IllegalStateException("Application references missing candidate"));
    }

    private ApplicationCv cv(JobApplication application) {
        return required(cvs.findByIds(Set.of(application.cvDocumentId())), application.cvDocumentId());
    }

    private CompanyMembershipSnapshot requireMember(UUID companyId, UUID userId, String role) {
        if (!("RECRUITER".equals(role) || "COMPANY_ADMIN".equals(role))) throw notFound();
        CompanyMembershipSnapshot membership = memberships.findByUserId(userId)
                .filter(value -> value.companyId().equals(companyId) && value.active()
                        && value.role().name().equals(role))
                .orElseThrow(ApplicationService::notFound);
        return membership;
    }

    private NoteAccess noteAccess(UUID applicationId, UUID userId, String role) {
        JobApplication application = applications.findById(applicationId).orElseThrow(ApplicationService::notFound);
        ApplicationJob job = required(jobs.findByIds(Set.of(application.jobId())), application.jobId());
        return new NoteAccess(application, job, requireMember(job.companyId(), userId, role), userId);
    }

    private NoteView noteView(RecruiterNote note, NoteAccess access) {
        var author = memberships.findActor(access.job().companyId(), note.authorUserId())
                .orElseThrow(() -> new IllegalStateException("Recruiter note author is unavailable"));
        boolean canEdit = note.authorUserId().equals(access.userId())
                || access.membership().role() == MembershipRole.COMPANY_ADMIN;
        return new NoteView(note.id(), note.version(), new NoteAuthor(author.userId(), author.displayName()),
                note.content(), note.createdAt(), note.updatedAt(), canEdit);
    }

    private static ApplicationStatusChanged statusChanged(UUID eventId, JobApplication application,
            UUID candidateUserId, ApplicationJob job, ApplicationStatus previousStatus,
            ApplicationStatus currentStatus, UUID actorUserId, Instant occurredAt) {
        return new ApplicationStatusChanged(eventId, application.id(), application.candidateProfileId(),
                candidateUserId, job.id(), job.title(), job.companyId(), previousStatus,
                currentStatus, actorUserId, occurredAt);
    }

    private static void requireVersion(JobApplication application, long expectedVersion) {
        if (application.version() != expectedVersion)
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT",
                    "The application changed. Refresh before retrying.");
    }

    private static ApplicationCard card(JobApplication application, ApplicationJob job) {
        return new ApplicationCard(application.id(), application.version(),
                new JobCard(job.id(), job.title(), new CompanyCard(job.companyId(), job.companyName())),
                application.currentStatus(), application.submittedAt(), application.updatedAt());
    }

    private static String optional(String value) {
        if (value == null) return null;
        String result = value.trim();
        return result.isEmpty() ? null : result;
    }

    private static <T> T required(T value) {
        if (value == null) throw new IllegalStateException("Application references missing data");
        return value;
    }

    private static <T> T required(Map<UUID, T> values, UUID id) { return required(values.get(id)); }
    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Application was not found.");
    }
    private static ApiException duplicate() {
        return new ApiException(HttpStatus.CONFLICT, "DUPLICATE_APPLICATION",
                "An active or accepted application already exists for this job.");
    }
    private static ApiException noteNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Recruiter note was not found.");
    }

    private record NoteAccess(JobApplication application, ApplicationJob job,
                              CompanyMembershipSnapshot membership, UUID userId) {}
}
