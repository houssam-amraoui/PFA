package com.recruitai.job.service;

import com.recruitai.candidate.api.CandidateVocabulary;
import com.recruitai.candidate.api.Readiness;
import com.recruitai.candidate.api.VocabularyEntry;
import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyDirectory;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanyMembershipSnapshot;
import com.recruitai.company.api.CompanySummary;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobAction;
import com.recruitai.job.api.JobChangeType;
import com.recruitai.job.api.JobChanged;
import com.recruitai.job.api.JobStatus;
import com.recruitai.job.api.JobDashboardAccess;
import com.recruitai.job.api.JobAdministration;
import com.recruitai.job.api.JobModerationAction;
import com.recruitai.job.dto.JobDtos.CompanyCard;
import com.recruitai.job.dto.JobDtos.CreateJobRequest;
import com.recruitai.job.dto.JobDtos.Eligibility;
import com.recruitai.job.dto.JobDtos.JobCard;
import com.recruitai.job.dto.JobDtos.JobDetail;
import com.recruitai.job.dto.JobDtos.JobInput;
import com.recruitai.job.dto.JobDtos.JobLanguageView;
import com.recruitai.job.dto.JobDtos.JobResponse;
import com.recruitai.job.dto.JobDtos.JobSkillView;
import com.recruitai.job.dto.JobDtos.ManagedJob;
import com.recruitai.job.dto.JobDtos.PageResponse;
import com.recruitai.job.dto.JobDtos.ReadinessView;
import com.recruitai.job.dto.JobDtos.UpdateJobRequest;
import com.recruitai.job.entity.Job;
import com.recruitai.job.entity.JobLanguage;
import com.recruitai.job.entity.JobSkill;
import com.recruitai.job.repository.JobRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobService implements JobDashboardAccess, JobAdministration {
    private static final String EMPTY_FILTER = "__NO_FILTER_VALUE__";
    private final JobRepository jobs;
    private final CompanyMembershipReader memberships;
    private final CompanyDirectory companies;
    private final CandidateVocabulary vocabulary;
    private final JobInputValidator validator;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public JobService(JobRepository jobs, CompanyMembershipReader memberships,
            CompanyDirectory companies, CandidateVocabulary vocabulary,
            JobInputValidator validator, ApplicationEventPublisher events, Clock clock) {
        this.jobs = jobs;
        this.memberships = memberships;
        this.companies = companies;
        this.vocabulary = vocabulary;
        this.validator = validator;
        this.events = events;
        this.clock = clock;
    }

    @Transactional
    public ManagedJob create(UUID userId, String role, CreateJobRequest request) {
        CompanyMembershipSnapshot membership = authorizeMembership(userId, role);
        validator.validate(request, false);
        Instant now = clock.instant();
        Job job = new Job(membership.companyId(), userId,
                JobInputValidator.display(request.title()), now);
        apply(job, request, now);
        jobs.saveAndFlush(job);
        publish(job, JobChangeType.CREATED, now);
        return managed(job, company(job.companyId()), requirements(List.of(job)));
    }

    @Transactional
    public ManagedJob update(UUID jobId, UUID userId, String role, UpdateJobRequest request) {
        CompanyMembershipSnapshot membership = authorizeMembership(userId, role);
        Job job = jobs.lockById(jobId).orElseThrow(JobService::notFound);
        authorizeOwner(job, membership);
        if (job.status() != JobStatus.DRAFT && job.status() != JobStatus.PUBLISHED)
            throw conflict("JOB_NOT_EDITABLE", "Closed or archived jobs cannot be edited.");
        checkVersion(job, request.version());
        validator.validate(request, job.status() == JobStatus.PUBLISHED);
        Instant now = clock.instant();
        job.updateContent(JobInputValidator.display(request.title()),
                JobInputValidator.optional(request.description()), JobInputValidator.optional(request.city()),
                JobInputValidator.optional(request.country()), request.workMode(), request.contractType(),
                request.minimumExperienceYears(), request.educationLevel(), request.applicationDeadline(), now);
        job.replaceSkills(List.of());
        job.replaceLanguages(List.of());
        jobs.flush();
        replaceRequirements(job, request);
        jobs.saveAndFlush(job);
        publish(job, JobChangeType.CONTENT_UPDATED, now);
        return managed(job, company(job.companyId()), requirements(List.of(job)));
    }

    @Transactional
    public ManagedJob publish(UUID jobId, UUID userId, String role, long version) {
        CompanyMembershipSnapshot membership = authorizeMembership(userId, role);
        UUID companyId = jobs.findCompanyIdById(jobId).orElseThrow(JobService::notFound);
        if (!membership.companyId().equals(companyId)) throw notFound();
        CompanySummary company = companies.lockById(companyId).orElseThrow(JobService::notFound);
        if (company.verificationStatus() != VerificationStatus.VERIFIED)
            throw conflict("COMPANY_NOT_VERIFIED", "The company must be verified before publishing jobs.");
        Job job = jobs.lockById(jobId).orElseThrow(JobService::notFound);
        checkVersion(job, version);
        if (job.status() != JobStatus.DRAFT)
            throw conflict("INVALID_JOB_TRANSITION", "Only draft jobs can be published.");
        validator.validateForPublication(job);
        Instant now = clock.instant();
        job.publish(now);
        jobs.saveAndFlush(job);
        publish(job, JobChangeType.PUBLISHED, now);
        return managed(job, company, requirements(List.of(job)));
    }

    @Transactional
    public ManagedJob close(UUID jobId, UUID userId, String role, long version) {
        CompanyMembershipSnapshot membership = authorizeMembership(userId, role);
        Job job = jobs.lockById(jobId).orElseThrow(JobService::notFound);
        authorizeOwner(job, membership);
        checkVersion(job, version);
        if (job.status() != JobStatus.PUBLISHED)
            throw conflict("INVALID_JOB_TRANSITION", "Only published jobs can be closed.");
        Instant now = clock.instant();
        job.close(now);
        jobs.saveAndFlush(job);
        publish(job, JobChangeType.CLOSED, now);
        return managed(job, company(job.companyId()), requirements(List.of(job)));
    }

    @Transactional
    public void archive(UUID jobId, UUID userId, String role, long version) {
        CompanyMembershipSnapshot membership = authorizeMembership(userId, role);
        Job job = jobs.lockById(jobId).orElseThrow(JobService::notFound);
        authorizeOwner(job, membership);
        if (job.status() == JobStatus.ARCHIVED) return;
        checkVersion(job, version);
        Instant now = clock.instant();
        job.archive(now);
        jobs.saveAndFlush(job);
        publish(job, JobChangeType.ARCHIVED, now);
    }

    @Transactional(readOnly = true)
    public PageResponse<JobCard> publicJobs(PublicJobQuery query, String role) {
        org.springframework.data.domain.Page<String> page = jobs.findPublicIds(clock.instant(), query.q(),
                query.workModes().isEmpty(), names(query.workModes()),
                query.contractTypes().isEmpty(), names(query.contractTypes()),
                query.city(), query.country(), query.companyId(), query.minExperience(),
                query.maxExperience(), query.educationLevels().isEmpty(), names(query.educationLevels()),
                query.skills().isEmpty(), safe(query.skills()), query.sortField(), query.sortDirection(),
                PageRequest.of(query.page(), query.size()));
        List<Job> ordered = ordered(page.getContent().stream().map(UUID::fromString).toList());
        Map<UUID, CompanySummary> companyMap = companyMap(ordered);
        List<JobCard> items = ordered.stream().map(job -> card(job, requiredCompany(companyMap, job.companyId()), role)).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    @Transactional(readOnly = true)
    public JobResponse get(UUID jobId, UUID userId, String role) {
        Job job = jobs.findById(jobId).orElseThrow(JobService::notFound);
        CompanySummary company = company(job.companyId());
        CompanyMembershipSnapshot membership = userId == null ? null : memberships.findByUserId(userId).orElse(null);
        if (membership != null && owns(job, membership) && roleMatches(membership, role))
            return managed(job, company, requirements(List.of(job)));
        if (!publiclyAvailable(job, company, clock.instant())) throw notFound();
        return detail(job, company, role, requirements(List.of(job)));
    }

    @Transactional(readOnly = true)
    public PageResponse<ManagedJob> companyJobs(UUID companyId, UUID userId, String role,
            CompanyJobQuery query) {
        CompanyMembershipSnapshot membership = authorizeMembership(userId, role);
        if (!membership.companyId().equals(companyId)) throw notFound();
        org.springframework.data.domain.Page<String> page = jobs.findCompanyIds(companyId, query.q(), query.statuses().isEmpty(),
                names(query.statuses()), query.workModes().isEmpty(), names(query.workModes()),
                query.contractTypes().isEmpty(), names(query.contractTypes()), query.sortField(),
                query.sortDirection(), PageRequest.of(query.page(), query.size()));
        List<Job> ordered = ordered(page.getContent().stream().map(UUID::fromString).toList());
        CompanySummary company = company(companyId);
        Requirements requirements = requirements(ordered);
        List<ManagedJob> items = ordered.stream().map(job -> managed(job, company, requirements)).toList();
        return new PageResponse<>(items, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public JobDashboardAccess.Summary company(UUID companyId, UUID userId, String role, int limit) {
        PageResponse<ManagedJob> recent = companyJobs(companyId, userId, role,
                new CompanyJobQuery(null, Set.of(), Set.of(), Set.of(), "createdAt", "desc", 0, limit));
        EnumMap<JobStatus, Long> counts = new EnumMap<>(JobStatus.class);
        for (JobStatus status : JobStatus.values()) counts.put(status, 0L);
        for (JobRepository.StatusCount value : jobs.countByCompanyAndStatus(companyId))
            counts.put(JobStatus.valueOf(value.getStatus()), value.getTotal());
        return new JobDashboardAccess.Summary(recent.totalElements(), Map.copyOf(counts),
                recent.items().stream().map(JobService::dashboardJob).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public JobAdministration.Counts counts() {
        EnumMap<JobStatus, Long> counts = new EnumMap<>(JobStatus.class);
        for (JobStatus status : JobStatus.values()) counts.put(status, 0L);
        for (JobRepository.StatusCount value : jobs.countByStatus())
            counts.put(JobStatus.valueOf(value.getStatus()), value.getTotal());
        return new JobAdministration.Counts(jobs.count(), Map.copyOf(counts));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, Long> countsByCompany(Collection<UUID> companyIds) {
        if (companyIds.isEmpty()) return Map.of();
        return jobs.countByCompanyIds(companyIds).stream().collect(Collectors.toUnmodifiableMap(
                JobRepository.CompanyCount::getCompanyId, JobRepository.CompanyCount::getTotal));
    }

    @Override
    @Transactional(readOnly = true)
    public JobAdministration.Page<JobAdministration.JobSummary> search(String q,
            Set<JobStatus> statuses, UUID companyId, Set<String> verificationStatuses,
            String sort, int page, int size) {
        String search = adminSearch(q);
        String[] sortParts = adminSort(sort);
        org.springframework.data.domain.Page<String> result = jobs.findAdminIds(search, statuses.isEmpty(), names(statuses), companyId,
                verificationStatuses.isEmpty(), safe(verificationStatuses), sortParts[0], sortParts[1],
                PageRequest.of(page, size));
        List<Job> ordered = ordered(result.getContent().stream().map(UUID::fromString).toList());
        Map<UUID, CompanySummary> companyMap = companyMap(ordered);
        Requirements requirements = requirements(ordered);
        return new JobAdministration.Page<>(ordered.stream().map(job -> adminJob(job,
                        requiredCompany(companyMap, job.companyId()), requirements)).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<JobAdministration.JobSummary> findById(UUID jobId) {
        return jobs.findById(jobId).map(job -> adminJob(job, company(job.companyId()),
                requirements(List.of(job))));
    }

    @Override
    @Transactional
    public JobAdministration.ModerationResult moderate(UUID jobId, UUID actorId,
            JobModerationAction action, String reason, long expectedVersion) {
        String normalizedReason = reason == null ? "" : reason.trim();
        if (normalizedReason.isEmpty() || normalizedReason.length() > 1000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "A moderation reason between 1 and 1000 characters is required.");
        }
        Job job = jobs.lockById(jobId).orElseThrow(JobService::notFound);
        checkVersion(job, expectedVersion);
        JobStatus previous = job.status();
        boolean valid = action == JobModerationAction.CLOSE && previous == JobStatus.PUBLISHED
                || action == JobModerationAction.ARCHIVE && previous != JobStatus.ARCHIVED;
        if (!valid) throw conflict("INVALID_JOB_TRANSITION",
                action == JobModerationAction.CLOSE
                        ? "Only published jobs can be closed by moderation."
                        : "Only non-archived jobs can be archived by moderation.");
        Instant now = clock.instant();
        job.moderate(action, normalizedReason, actorId, now);
        jobs.saveAndFlush(job);
        publish(job, action == JobModerationAction.CLOSE
                ? JobChangeType.CLOSED : JobChangeType.ARCHIVED, now);
        return new JobAdministration.ModerationResult(adminJob(job, company(job.companyId()),
                requirements(List.of(job))), previous);
    }

    private void apply(Job job, JobInput request, Instant now) {
        job.updateContent(JobInputValidator.display(request.title()),
                JobInputValidator.optional(request.description()), JobInputValidator.optional(request.city()),
                JobInputValidator.optional(request.country()), request.workMode(), request.contractType(),
                request.minimumExperienceYears(), request.educationLevel(), request.applicationDeadline(), now);
        replaceRequirements(job, request);
    }

    private void replaceRequirements(Job job, JobInput request) {
        List<JobSkill> skillRequirements = request.skills().stream().map(input -> {
            VocabularyEntry skill = vocabulary.resolveSkill(input.name());
            return new JobSkill(job, skill.id(), input.required(), input.weight());
        }).toList();
        List<JobLanguage> languageRequirements = request.languages().stream().map(input -> {
            VocabularyEntry language = vocabulary.resolveLanguage(input.name());
            return new JobLanguage(job, language.id(), input.minimumLevel(), input.required());
        }).toList();
        job.replaceSkills(skillRequirements);
        job.replaceLanguages(languageRequirements);
    }

    private CompanyMembershipSnapshot authorizeMembership(UUID userId, String role) {
        CompanyMembershipSnapshot membership = memberships.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Active company membership required"));
        if (!membership.active() || !roleMatches(membership, role))
            throw new AccessDeniedException("Active recruiter membership required");
        return membership;
    }

    private static boolean roleMatches(CompanyMembershipSnapshot membership, String role) {
        if (role == null) return false;
        return switch (membership.role()) {
            case RECRUITER -> "RECRUITER".equals(role);
            case COMPANY_ADMIN -> "COMPANY_ADMIN".equals(role);
        };
    }

    private static boolean owns(Job job, CompanyMembershipSnapshot membership) {
        return membership.active() && membership.companyId().equals(job.companyId());
    }

    private static void authorizeOwner(Job job, CompanyMembershipSnapshot membership) {
        if (!owns(job, membership)) throw notFound();
    }

    private static void checkVersion(Job job, long expected) {
        if (job.version() != expected)
            throw conflict("VERSION_CONFLICT", "The job changed. Refresh before retrying.");
    }

    private CompanySummary company(UUID companyId) {
        return companies.findById(companyId).orElseThrow(JobService::notFound);
    }

    private static boolean publiclyAvailable(Job job, CompanySummary company, Instant now) {
        return job.status() == JobStatus.PUBLISHED
                && company.verificationStatus() == VerificationStatus.VERIFIED
                && job.applicationDeadline() != null && job.applicationDeadline().isAfter(now);
    }

    private List<Job> ordered(List<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        Map<UUID, Job> byId = jobs.findAllById(ids).stream()
                .collect(Collectors.toMap(Job::id, Function.identity()));
        return ids.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
    }

    private Map<UUID, CompanySummary> companyMap(Collection<Job> values) {
        return companies.findByIds(values.stream().map(Job::companyId).collect(Collectors.toSet()));
    }

    private static CompanySummary requiredCompany(Map<UUID, CompanySummary> values, UUID companyId) {
        CompanySummary company = values.get(companyId);
        if (company == null) throw notFound();
        return company;
    }

    private JobCard card(Job job, CompanySummary company, String role) {
        return new JobCard(job.id(), job.title(), companyCard(company), job.city(), job.country(),
                job.workMode(), job.contractType(), job.minimumExperienceYears(), job.status(),
                job.applicationDeadline(), job.publishedAt(), eligibility(role));
    }

    private JobDetail detail(Job job, CompanySummary company, String role, Requirements requirements) {
        return new JobDetail(job.id(), job.title(), companyCard(company), job.city(), job.country(),
                job.workMode(), job.contractType(), job.minimumExperienceYears(), job.status(),
                job.applicationDeadline(), job.publishedAt(), eligibility(role), job.description(),
                job.educationLevel(), skillViews(job, requirements.skills()),
                languageViews(job, requirements.languages()), null);
    }

    private ManagedJob managed(Job job, CompanySummary company, Requirements requirements) {
        return new ManagedJob(job.id(), job.title(), companyCard(company), job.city(), job.country(),
                job.workMode(), job.contractType(), job.minimumExperienceYears(), job.status(),
                job.applicationDeadline(), job.publishedAt(), new Eligibility(false, "CANDIDATE_REQUIRED"),
                job.description(), job.educationLevel(), skillViews(job, requirements.skills()),
                languageViews(job, requirements.languages()), null, job.version(), job.createdAt(),
                job.updatedAt(), job.createdByUserId(), new ReadinessView(Readiness.NOT_READY,
                "MATCHING_NOT_AVAILABLE", job.updatedAt()), 0, actions(job.status()));
    }

    private static JobDashboardAccess.RecentJob dashboardJob(ManagedJob value) {
        return new JobDashboardAccess.RecentJob(value.id(), value.title(),
                new JobDashboardAccess.DashboardCompany(value.company().id(), value.company().name(), value.company().logoUrl()),
                value.city(), value.country(), value.workMode(), value.contractType(), value.minimumExperienceYears(),
                value.status(), value.applicationDeadline(), value.publishedAt(),
                new JobDashboardAccess.DashboardEligibility(value.eligibility().canApply(), value.eligibility().reasonCode()),
                value.description(), value.educationLevel(),
                value.skills().stream().map(item -> new JobDashboardAccess.DashboardSkill(
                        item.id(), item.name(), item.required(), item.weight())).toList(),
                value.languages().stream().map(item -> new JobDashboardAccess.DashboardLanguage(
                        item.id(), item.name(), item.minimumLevel(), item.required())).toList(),
                value.currentApplication() == null ? null : new JobDashboardAccess.DashboardCurrentApplication(
                        value.currentApplication().id(), value.currentApplication().status()),
                value.version(), value.createdAt(), value.updatedAt(),
                value.createdByUserId(), new JobDashboardAccess.DashboardReadiness(
                        value.readiness().matching(), value.readiness().reasonCode(), value.readiness().updatedAt()),
                value.applicationCount(), value.allowedActions());
    }

    private static Eligibility eligibility(String role) {
        if (role == null) return new Eligibility(false, "SIGN_IN_REQUIRED");
        if (!"CANDIDATE".equals(role)) return new Eligibility(false, "CANDIDATE_REQUIRED");
        return new Eligibility(true, null);
    }

    private static CompanyCard companyCard(CompanySummary company) {
        return new CompanyCard(company.id(), company.name(), company.logoUrl());
    }

    private JobAdministration.JobSummary adminJob(Job job, CompanySummary company,
            Requirements requirements) {
        List<JobModerationAction> allowed = switch (job.status()) {
            case DRAFT, CLOSED -> List.of(JobModerationAction.ARCHIVE);
            case PUBLISHED -> List.of(JobModerationAction.CLOSE, JobModerationAction.ARCHIVE);
            case ARCHIVED -> List.of();
        };
        return new JobAdministration.JobSummary(job.id(), job.title(),
                new JobAdministration.CompanyView(company.id(), company.name(), company.logoUrl()),
                job.city(), job.country(), name(job.workMode()), name(job.contractType()),
                job.minimumExperienceYears(), job.status(), job.applicationDeadline(), job.publishedAt(),
                job.description(), name(job.educationLevel()),
                skillViews(job, requirements.skills()).stream().map(skill ->
                        new JobAdministration.SkillView(skill.id(), skill.name(), skill.required(), skill.weight())).toList(),
                languageViews(job, requirements.languages()).stream().map(language ->
                        new JobAdministration.LanguageView(language.id(), language.name(),
                                language.minimumLevel().name(), language.required())).toList(),
                job.version(), job.createdAt(), job.updatedAt(), company.verificationStatus().name(),
                new JobAdministration.ModerationView(job.moderationAction(),
                        job.moderationReason(), job.moderatedAt()), allowed);
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    private static String adminSearch(String q) {
        if (q == null) return null;
        String value = q.trim();
        if (value.isEmpty() || value.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Search text must contain between 1 and 200 characters.");
        }
        return "%" + value.toLowerCase(Locale.ROOT).replace("!", "!!")
                .replace("%", "!%").replace("_", "!_") + "%";
    }

    private static String[] adminSort(String raw) {
        String value = raw == null ? "createdAt,desc" : raw;
        String[] parts = value.split(",", -1);
        if (parts.length != 2 || !Set.of("createdAt", "title", "status").contains(parts[0])
                || !Set.of("asc", "desc").contains(parts[1])) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Sort must use createdAt, title, or status with asc or desc direction.");
        }
        return parts;
    }

    private Requirements requirements(Collection<Job> values) {
        Set<UUID> skillIds = values.stream().flatMap(job -> job.skills().stream())
                .map(JobSkill::skillId).collect(Collectors.toSet());
        Set<UUID> languageIds = values.stream().flatMap(job -> job.languages().stream())
                .map(JobLanguage::languageId).collect(Collectors.toSet());
        return new Requirements(vocabulary.findSkills(skillIds), vocabulary.findLanguages(languageIds));
    }

    private static List<JobSkillView> skillViews(Job job, Map<UUID, VocabularyEntry> vocabulary) {
        List<JobSkillView> result = new ArrayList<>();
        for (JobSkill requirement : job.skills()) {
            VocabularyEntry entry = vocabulary.get(requirement.skillId());
            if (entry == null) throw new IllegalStateException("Missing skill vocabulary");
            result.add(new JobSkillView(entry.id(), entry.displayName(), requirement.required(), requirement.weight()));
        }
        result.sort(java.util.Comparator.comparing(JobSkillView::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(result);
    }

    private static List<JobLanguageView> languageViews(Job job, Map<UUID, VocabularyEntry> vocabulary) {
        List<JobLanguageView> result = new ArrayList<>();
        for (JobLanguage requirement : job.languages()) {
            VocabularyEntry entry = vocabulary.get(requirement.languageId());
            if (entry == null) throw new IllegalStateException("Missing language vocabulary");
            result.add(new JobLanguageView(entry.id(), entry.displayName(), requirement.minimumLevel(), requirement.required()));
        }
        result.sort(java.util.Comparator.comparing(JobLanguageView::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(result);
    }

    private static Set<JobAction> actions(JobStatus status) {
        return switch (status) {
            case DRAFT -> EnumSet.of(JobAction.EDIT, JobAction.PUBLISH, JobAction.ARCHIVE);
            case PUBLISHED -> EnumSet.of(JobAction.EDIT, JobAction.CLOSE, JobAction.ARCHIVE, JobAction.VIEW_MATCHES);
            case CLOSED -> EnumSet.of(JobAction.ARCHIVE);
            case ARCHIVED -> Set.of();
        };
    }

    private void publish(Job job, JobChangeType type, Instant now) {
        events.publishEvent(new JobChanged(job.id(), job.companyId(), job.contentRevision(), job.status(), type, now));
    }

    private static <E extends Enum<E>> Set<String> names(Set<E> values) {
        if (values.isEmpty()) return Set.of(EMPTY_FILTER);
        return values.stream().map(Enum::name).collect(Collectors.toUnmodifiableSet());
    }

    private static Set<String> safe(Set<String> values) {
        return values.isEmpty() ? Set.of(EMPTY_FILTER) : values;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Job was not found.");
    }

    private static ApiException conflict(String code, String detail) {
        return new ApiException(HttpStatus.CONFLICT, code, detail);
    }

    private record Requirements(Map<UUID, VocabularyEntry> skills,
                                Map<UUID, VocabularyEntry> languages) {}
}
