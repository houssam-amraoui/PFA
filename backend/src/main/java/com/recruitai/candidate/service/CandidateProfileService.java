package com.recruitai.candidate.service;

import com.recruitai.candidate.api.*;
import com.recruitai.candidate.dto.CandidateDtos.*;
import com.recruitai.candidate.entity.*;
import com.recruitai.candidate.repository.*;
import com.recruitai.common.exception.ApiException;
import com.recruitai.user.api.*;
import java.time.*;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CandidateProfileService implements CandidateProfileCvAccess, CandidateAnalysisProfileAccess,
        CandidateMatchingAccess, CandidateOwnershipAccess, CandidateApplicationAccess, CandidateDashboardAccess {
    private final CandidateProfileRepository profiles;
    private final SkillRepository skills;
    private final LanguageRepository languages;
    private final UserAccountService users;
    private final CandidateProfileValidator validator;
    private final CandidateProfileMapper mapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public CandidateProfileService(CandidateProfileRepository profiles, SkillRepository skills,
            LanguageRepository languages, UserAccountService users, CandidateProfileValidator validator,
            CandidateProfileMapper mapper, ApplicationEventPublisher events, Clock clock) {
        this.profiles = profiles; this.skills = skills; this.languages = languages; this.users = users;
        this.validator = validator; this.mapper = mapper; this.events = events; this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CandidateProfileView getCurrent(UUID userId, String authenticatedRole) {
        UserAccount user = authorize(userId, authenticatedRole);
        CandidateProfile profile = profiles.findByUserId(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        return mapper.toView(profile, user);
    }

    @Override
    @Transactional(readOnly = true)
    public UUID requireOwnedProfileId(UUID userId, String authenticatedRole) {
        return requireOwnedCandidate(userId, authenticatedRole).profileId();
    }

    @Override
    @Transactional
    public CandidateOwner lockOwnedCandidate(UUID userId, String authenticatedRole) {
        UserAccount user = authorize(userId, authenticatedRole);
        CandidateProfile profile = profiles.lockByUserId(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        return owner(profile, user);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateOwner requireOwnedCandidate(UUID userId, String authenticatedRole) {
        UserAccount user = authorize(userId, authenticatedRole);
        CandidateProfile profile = profiles.findByUserId(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        return owner(profile, user);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateDashboardAccess.ProfileSummary profile(UUID userId, String authenticatedRole) {
        authorize(userId, authenticatedRole);
        CandidateProfile profile = profiles.findByUserId(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        EnumSet<CandidateDashboardAccess.MissingSection> missing =
                EnumSet.noneOf(CandidateDashboardAccess.MissingSection.class);
        if (blank(profile.city()) || blank(profile.country()))
            missing.add(CandidateDashboardAccess.MissingSection.BASICS);
        if (blank(profile.headline()) || (profile.skills().isEmpty() && profile.experiences().isEmpty()))
            missing.add(CandidateDashboardAccess.MissingSection.PROFESSIONAL);
        if (profile.preferredJobTitles().isEmpty() || profile.preferredWorkModes().isEmpty()
                || profile.preferredContractTypes().isEmpty())
            missing.add(CandidateDashboardAccess.MissingSection.PREFERENCES);
        return new CandidateDashboardAccess.ProfileSummary(profile.id(), profile.version(), Set.copyOf(missing));
    }

    @Transactional
    public CandidateProfileView updateCurrent(UUID userId, String authenticatedRole, UpdateCandidateProfileRequest request) {
        UserAccount user = authorize(userId, authenticatedRole);
        validator.validate(request);
        CandidateProfile profile = profiles.findByUserId(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        if (profile.version() != request.version())
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "The profile changed. Refresh before retrying.");

        Instant now = clock.instant();
        profile.updateScalars(optional(request.city()), optional(request.country()), optional(request.phone()),
                optional(request.headline()), optional(request.summary()), request.totalExperienceYears(),
                request.educationLevel(), request.profileVisibility(), now);
        profile.replaceSkills(List.of());
        profile.replaceLanguages(List.of());
        profile.replacePreferences(List.of(), List.of(), Set.of(), Set.of());
        profiles.flush();
        profile.replaceSkills(request.skills().stream().map(item -> new CandidateSkill(profile,
                skill(item.name()), item.proficiencyLevel(), item.yearsOfExperience(), CandidateSkillSource.MANUAL)).toList());
        profile.replaceLanguages(request.languages().stream().map(item -> new CandidateLanguage(profile,
                language(item.name()), item.level())).toList());
        profile.replaceExperiences(indexed(request.experiences(), (item, index) -> new Experience(profile,
                display(item.jobTitle()), display(item.companyName()), first(item.startDate()),
                item.endDate() == null ? null : first(item.endDate()), item.current(), optional(item.description()), index)));
        profile.replaceEducation(indexed(request.education(), (item, index) -> new Education(profile,
                display(item.degree()), optional(item.fieldOfStudy()), display(item.institution()), item.level(),
                item.startDate() == null ? null : first(item.startDate()), item.endDate() == null ? null : first(item.endDate()), index)));
        profile.replaceCertifications(indexed(request.certifications(), (item, index) -> new Certification(profile,
                display(item.name()), optional(item.issuer()), item.issueDate(), item.expirationDate(),
                optional(item.credentialUrl()), index)));
        profile.replacePreferences(
                request.preferredJobTitles().stream().map(value -> new PreferredTitle(normalized(value), display(value))).toList(),
                request.preferredLocations().stream().map(value -> new PreferredLocation(value.country(),
                        normalized(value.city()), optional(value.city()))).toList(),
                request.preferredWorkModes(), request.preferredContractTypes());

        UserAccount updatedUser = users.updateIdentity(userId, display(request.firstName()), display(request.lastName()), now);
        profiles.saveAndFlush(profile);
        events.publishEvent(new CandidateProfileChanged(profile.id(), userId, profile.profileRevision(), now));
        return mapper.toView(profile, updatedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateProfileReference requireOwned(UUID userId, String authenticatedRole) {
        authorize(userId, authenticatedRole);
        CandidateProfile profile = profiles.findByUserId(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        return reference(profile);
    }

    @Override
    @Transactional
    public CandidateProfileReference lockOwned(UUID userId, String authenticatedRole, long expectedVersion) {
        authorize(userId, authenticatedRole);
        CandidateProfile profile = profiles.lockByUserId(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        if (profile.version() != expectedVersion)
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "The profile changed. Refresh before retrying.");
        return reference(profile);
    }

    @Override
    @Transactional
    public CandidateProfileReference lockOwned(UUID userId, String authenticatedRole) {
        authorize(userId, authenticatedRole);
        return reference(profiles.lockByUserId(userId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found.")));
    }

    @Override
    @Transactional
    public void primaryCvChanged(UUID profileId, Instant changedAt) {
        CandidateProfile profile = profiles.findById(profileId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        profile.primaryCvChanged(changedAt);
        profiles.saveAndFlush(profile);
    }

    @Override
    @Transactional
    public AdoptionOutcome adoptReviewedAnalysis(UUID profileId, UUID userId, String authenticatedRole,
            long expectedVersion, UUID analysisId, ProfessionalData professional, Instant changedAt) {
        UserAccount user = authorize(userId, authenticatedRole);
        validator.validate(professional);
        CandidateProfile profile = profiles.lockById(profileId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        if (!profile.userId().equals(userId)) throw new AccessDeniedException("Candidate access required");
        if (profile.version() != expectedVersion)
            throw new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "The profile changed. Refresh before retrying.");

        applyProfessional(profile, analysisId, professional, CandidateSkillSource.AI_REVIEWED, changedAt);
        events.publishEvent(new CandidateProfileChanged(profile.id(), userId, profile.profileRevision(), changedAt));
        return new AdoptionOutcome(analysisSnapshot(profile, user), profile.profileRevision());
    }

    @Override
    @Transactional(readOnly = true)
    public EmbeddingSource requireEmbeddingSource(UUID profileId, UUID analysisId, long profileRevision) {
        CandidateProfile profile = profiles.findById(profileId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        if (!Objects.equals(profile.sourceAnalysisId(), analysisId) || profile.profileRevision() != profileRevision)
            throw new ApiException(HttpStatus.CONFLICT, "STALE_EMBEDDING_SOURCE", "The candidate profile changed.");
        return new EmbeddingSource(profile.id(), analysisId, profile.profileRevision(), professional(profile));
    }

    @Override
    @Transactional
    public EmbeddingSource lockEmbeddingSource(UUID profileId, UUID analysisId, long profileRevision) {
        CandidateProfile profile = profiles.lockById(profileId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        if (!Objects.equals(profile.sourceAnalysisId(), analysisId) || profile.profileRevision() != profileRevision)
            throw new ApiException(HttpStatus.CONFLICT, "STALE_EMBEDDING_SOURCE", "The candidate profile changed.");
        return new EmbeddingSource(profile.id(), analysisId, profile.profileRevision(), professional(profile));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EmbeddingSource> findEmbeddingSource(UUID profileId) {
        return profiles.findById(profileId)
                .filter(profile -> profile.sourceAnalysisId() != null)
                .map(profile -> new EmbeddingSource(profile.id(), profile.sourceAnalysisId(),
                        profile.profileRevision(), professional(profile)));
    }

    @Override
    @Transactional(readOnly = true)
    public EmbeddingSourcePage findEmbeddingSources(int page, int size) {
        var profilesPage = profiles.findBySourceAnalysisIdIsNotNullOrderByIdAsc(
                org.springframework.data.domain.PageRequest.of(page, size));
        return new EmbeddingSourcePage(profilesPage.getContent().stream()
                .map(profile -> new EmbeddingSource(profile.id(), profile.sourceAnalysisId(),
                        profile.profileRevision(), professional(profile))).toList(), profilesPage.hasNext());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CandidateMatchSource> findOwned(UUID userId, String authenticatedRole) {
        UserAccount user = authorize(userId, authenticatedRole);
        return profiles.findByUserId(userId).map(profile -> matchingSource(profile, user));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CandidateMatchSource> findById(UUID profileId) {
        return profiles.findById(profileId).flatMap(profile -> users.findById(profile.userId())
                .map(user -> matchingSource(profile, user)));
    }

    @Override
    @Transactional(readOnly = true)
    public CandidateMatchSourcePage findAnalyzed(int page, int size) {
        var result = profiles.findBySourceAnalysisIdIsNotNullOrderByIdAsc(
                org.springframework.data.domain.PageRequest.of(page, size));
        return new CandidateMatchSourcePage(result.getContent().stream().map(profile ->
                users.findById(profile.userId()).map(user -> matchingSource(profile, user))
                        .orElseThrow(() -> new IllegalStateException("Candidate account is missing"))).toList(),
                result.hasNext());
    }

    @Override
    @Transactional
    public Optional<InitialAdoption> tryAdoptInitialAnalysis(UUID profileId, long expectedProfileVersion,
            UUID analysisId, ProfessionalData professional, Instant changedAt) {
        validator.validate(professional);
        CandidateProfile profile = profiles.lockById(profileId).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Candidate profile was not found."));
        if (profile.version() != expectedProfileVersion || !profile.professionalContentEmpty()) return Optional.empty();
        applyProfessional(profile, analysisId, professional, CandidateSkillSource.AI, changedAt);
        events.publishEvent(new CandidateProfileChanged(profile.id(), profile.userId(), profile.profileRevision(), changedAt));
        return Optional.of(new InitialAdoption(profile.version(), profile.profileRevision()));
    }

    private UserAccount authorize(UUID userId, String authenticatedRole) {
        UserAccount user = users.findById(userId).orElseThrow(() -> new AccessDeniedException("Account unavailable"));
        if (!user.enabled() || user.role() != UserRole.CANDIDATE || !UserRole.CANDIDATE.name().equals(authenticatedRole))
            throw new AccessDeniedException("Candidate access required");
        return user;
    }
    private Skill skill(String name) {
        String normalized = normalized(name);
        return skills.findByNormalizedName(normalized).orElseGet(() -> skills.save(new Skill(normalized, display(name))));
    }
    private Language language(String name) {
        String normalized = normalized(name);
        return languages.findByNormalizedName(normalized).orElseGet(() -> languages.save(new Language(normalized, display(name))));
    }
    private static LocalDate first(YearMonth value) { return value.atDay(1); }
    private static String normalized(String value) { return CandidateProfileValidator.normalized(value); }
    private static String display(String value) { return CandidateProfileValidator.display(value); }
    private static String optional(String value) { return CandidateProfileValidator.optional(value); }
    private static boolean blank(String value) { return value == null || value.isBlank(); }
    private static <T, R> List<R> indexed(List<T> values, IndexedMapper<T, R> mapper) {
        List<R> result = new ArrayList<>(values.size());
        for (int index = 0; index < values.size(); index++) result.add(mapper.map(values.get(index), index));
        return result;
    }
    private static CandidateProfileReference reference(CandidateProfile profile) {
        return new CandidateProfileReference(profile.id(), profile.userId(), profile.version(), profile.sourceAnalysisId());
    }

    private static CandidateOwner owner(CandidateProfile profile, UserAccount user) {
        return new CandidateOwner(profile.id(), user.id(),
                user.firstName() + " " + user.lastName(), user.role().name());
    }

    private CandidateProfileSnapshot analysisSnapshot(CandidateProfile profile, UserAccount user) {
        List<CandidateAnalysisProfileAccess.SkillView> skillViews = profile.skills().stream()
                .sorted(Comparator.comparing(item -> item.skill().displayName(), String.CASE_INSENSITIVE_ORDER))
                .map(item -> new CandidateAnalysisProfileAccess.SkillView(item.skill().id(), item.skill().displayName(),
                        item.proficiencyLevel(), item.yearsOfExperience(), item.source())).toList();
        List<CandidateAnalysisProfileAccess.LanguageView> languageViews = profile.languages().stream()
                .sorted(Comparator.comparing(item -> item.language().displayName(), String.CASE_INSENSITIVE_ORDER))
                .map(item -> new CandidateAnalysisProfileAccess.LanguageView(item.language().id(),
                        item.language().displayName(), item.level())).toList();
        List<CandidateAnalysisProfileAccess.ExperienceView> experienceViews = profile.experiences().stream()
                .map(item -> new CandidateAnalysisProfileAccess.ExperienceView(item.id(), item.jobTitle(),
                        item.companyName(), YearMonth.from(item.startDate()),
                        item.endDate() == null ? null : YearMonth.from(item.endDate()), item.current(), item.description())).toList();
        List<CandidateAnalysisProfileAccess.EducationView> educationViews = profile.education().stream()
                .map(item -> new CandidateAnalysisProfileAccess.EducationView(item.id(), item.degree(),
                        item.fieldOfStudy(), item.institution(), item.level(),
                        item.startDate() == null ? null : YearMonth.from(item.startDate()),
                        item.endDate() == null ? null : YearMonth.from(item.endDate()))).toList();
        List<CandidateAnalysisProfileAccess.CertificationView> certificationViews = profile.certifications().stream()
                .map(item -> new CandidateAnalysisProfileAccess.CertificationView(item.id(), item.name(), item.issuer(),
                        item.issueDate(), item.expirationDate(), item.credentialUrl())).toList();
        List<String> titles = profile.preferredJobTitles().stream().map(PreferredTitle::displayTitle)
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
        List<CandidateAnalysisProfileAccess.LocationView> locations = profile.preferredLocations().stream()
                .sorted(Comparator.comparing(PreferredLocation::country).thenComparing(PreferredLocation::cityKey))
                .map(item -> new CandidateAnalysisProfileAccess.LocationView(item.city(), item.country())).toList();
        return new CandidateProfileSnapshot(profile.id(), profile.userId(), user.email(), user.firstName(), user.lastName(),
                profile.city(), profile.country(), profile.phone(), profile.headline(), profile.summary(),
                profile.totalExperienceYears(), profile.educationLevel(), skillViews, experienceViews, educationViews,
                certificationViews, languageViews, titles, locations, profile.preferredWorkModes(),
                profile.preferredContractTypes(), profile.profileVisibility(), profile.version(), null,
                profile.sourceAnalysisId(), new CandidateAnalysisProfileAccess.ReadinessView(
                        Readiness.PENDING, Readiness.NOT_READY, "EMBEDDING_PENDING", profile.updatedAt()), profile.updatedAt());
    }

    private void applyProfessional(CandidateProfile profile, UUID analysisId, ProfessionalData professional,
            CandidateSkillSource source, Instant changedAt) {
        profile.adoptAnalysis(analysisId, optional(professional.headline()), optional(professional.summary()),
                professional.totalExperienceYears(), professional.educationLevel(), changedAt);
        profile.replaceSkills(List.of()); profile.replaceLanguages(List.of()); profiles.flush();
        profile.replaceSkills(professional.skills().stream().map(item -> new CandidateSkill(profile,
                skill(item.name()), item.proficiencyLevel(), item.yearsOfExperience(), source)).toList());
        profile.replaceLanguages(professional.languages().stream().map(item -> new CandidateLanguage(profile,
                language(item.name()), item.level())).toList());
        profile.replaceExperiences(indexed(professional.experiences(), (item, index) -> new Experience(profile,
                display(item.jobTitle()), display(item.companyName()), first(item.startDate()),
                item.endDate() == null ? null : first(item.endDate()), item.current(), optional(item.description()), index)));
        profile.replaceEducation(indexed(professional.education(), (item, index) -> new Education(profile,
                display(item.degree()), optional(item.fieldOfStudy()), display(item.institution()), item.level(),
                item.startDate() == null ? null : first(item.startDate()), item.endDate() == null ? null : first(item.endDate()), index)));
        profile.replaceCertifications(indexed(professional.certifications(), (item, index) -> new Certification(profile,
                display(item.name()), optional(item.issuer()), item.issueDate(), item.expirationDate(),
                optional(item.credentialUrl()), index)));
        profiles.saveAndFlush(profile);
    }

    private static ProfessionalData professional(CandidateProfile profile) {
        return new ProfessionalData(profile.headline(), profile.summary(), profile.totalExperienceYears(),
                profile.educationLevel(),
                profile.skills().stream().sorted(Comparator.comparing(item -> item.skill().normalizedName()))
                        .map(item -> new SkillData(item.skill().displayName(), item.proficiencyLevel(), item.yearsOfExperience())).toList(),
                profile.experiences().stream().map(item -> new ExperienceData(item.jobTitle(), item.companyName(),
                        YearMonth.from(item.startDate()), item.endDate() == null ? null : YearMonth.from(item.endDate()),
                        item.current(), item.description())).toList(),
                profile.education().stream().map(item -> new EducationData(item.degree(), item.fieldOfStudy(),
                        item.institution(), item.level(), item.startDate() == null ? null : YearMonth.from(item.startDate()),
                        item.endDate() == null ? null : YearMonth.from(item.endDate()))).toList(),
                profile.certifications().stream().map(item -> new CertificationData(item.name(), item.issuer(),
                        item.issueDate(), item.expirationDate(), item.credentialUrl())).toList(),
                profile.languages().stream().sorted(Comparator.comparing(item -> item.language().normalizedName()))
                        .map(item -> new LanguageData(item.language().displayName(), item.level())).toList());
    }

    private CandidateMatchSource matchingSource(CandidateProfile profile, UserAccount user) {
        return new CandidateMatchSource(profile.id(), profile.userId(),
                user.firstName() + " " + user.lastName(), profile.headline(), profile.summary(), profile.city(), profile.country(),
                profile.totalExperienceYears(), profile.educationLevel(), profile.profileVisibility(), user.enabled(),
                profile.profileRevision(), profile.sourceAnalysisId(),
                profile.skills().stream().map(item -> new CandidateMatchingAccess.CandidateSkillRef(
                        item.skill().id(), item.skill().displayName(), item.proficiencyLevel(), item.yearsOfExperience(), item.source())).toList(),
                profile.experiences().stream().map(item -> new CandidateMatchingAccess.ExperienceRef(item.id(), item.jobTitle(),
                        item.companyName(), YearMonth.from(item.startDate()), item.endDate()==null?null:YearMonth.from(item.endDate()),
                        item.current(), item.description())).toList(),
                profile.education().stream().map(item -> new CandidateMatchingAccess.EducationRef(item.id(), item.degree(),
                        item.fieldOfStudy(), item.institution(), item.level(), item.startDate()==null?null:YearMonth.from(item.startDate()),
                        item.endDate()==null?null:YearMonth.from(item.endDate()))).toList(),
                profile.certifications().stream().map(item -> new CandidateMatchingAccess.CertificationRef(item.id(), item.name(),
                        item.issuer(), item.issueDate(), item.expirationDate(), item.credentialUrl())).toList(),
                profile.languages().stream().map(item -> new CandidateMatchingAccess.CandidateLanguageRef(
                        item.language().id(), item.language().displayName(), item.level())).toList(),
                profile.preferredWorkModes(), profile.preferredLocations().stream().map(item ->
                        new CandidateMatchingAccess.Location(item.country(), item.city())).toList(), profile.updatedAt());
    }
    @FunctionalInterface private interface IndexedMapper<T, R> { R map(T value, int index); }
}
