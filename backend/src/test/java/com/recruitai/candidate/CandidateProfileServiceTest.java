package com.recruitai.candidate;

import com.recruitai.candidate.api.*;
import com.recruitai.candidate.dto.CandidateDtos.*;
import com.recruitai.candidate.entity.*;
import com.recruitai.candidate.repository.*;
import com.recruitai.candidate.service.*;
import com.recruitai.common.exception.ApiException;
import com.recruitai.user.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class CandidateProfileServiceTest {
    CandidateProfileRepository profiles = mock(CandidateProfileRepository.class);
    SkillRepository skills = mock(SkillRepository.class);
    LanguageRepository languages = mock(LanguageRepository.class);
    UserAccountService users = mock(UserAccountService.class);
    ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    CandidateProfileService service;
    UUID userId = UUID.randomUUID();
    Instant now = Instant.parse("2026-09-24T00:00:00Z");
    UserAccount candidate = new UserAccount(userId, "Ada", "Lovelace", "ada@example.com", "hash",
            UserRole.CANDIDATE, true, now, 0, 0);

    @BeforeEach
    void setup() {
        service = new CandidateProfileService(profiles, skills, languages, users,
                new CandidateProfileValidator(), new CandidateProfileMapper(), events,
                Clock.fixed(now, ZoneOffset.UTC));
        when(users.findById(userId)).thenReturn(Optional.of(candidate));
    }

    @Test
    void updatesEveryNestedCollectionNormalizesVocabularyAndPublishesEvent() {
        CandidateProfile profile = new CandidateProfile(userId, now.minusSeconds(60));
        when(profiles.findByUserId(userId)).thenReturn(Optional.of(profile));
        when(skills.findByNormalizedName("spring boot")).thenReturn(Optional.empty());
        when(skills.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(languages.findByNormalizedName("english")).thenReturn(Optional.empty());
        when(languages.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(users.updateIdentity(eq(userId), eq("Augusta"), eq("King"), eq(now)))
                .thenReturn(new UserAccount(userId, "Augusta", "King", candidate.email(), "hash",
                        UserRole.CANDIDATE, true, now, 0, 1));
        when(profiles.saveAndFlush(profile)).thenReturn(profile);

        CandidateProfileView result = service.updateCurrent(userId, "CANDIDATE", validRequest());

        assertThat(result.firstName()).isEqualTo("Augusta");
        assertThat(result.skills()).extracting(SkillView::name).containsExactly("Spring Boot");
        assertThat(result.skills()).extracting(SkillView::source).containsExactly(CandidateSkillSource.MANUAL);
        assertThat(result.experiences()).hasSize(1);
        assertThat(result.education()).hasSize(1);
        assertThat(result.certifications()).hasSize(1);
        assertThat(result.languages()).extracting(LanguageView::name).containsExactly("English");
        assertThat(result.preferredJobTitles()).containsExactly("Backend Developer");
        assertThat(result.preferredLocations()).containsExactly(new LocationView("Casablanca", "MA"));
        assertThat(profile.profileRevision()).isEqualTo(1);

        ArgumentCaptor<Skill> savedSkill = ArgumentCaptor.forClass(Skill.class);
        verify(skills).save(savedSkill.capture());
        assertThat(savedSkill.getValue().normalizedName()).isEqualTo("spring boot");
        ArgumentCaptor<CandidateProfileChanged> event = ArgumentCaptor.forClass(CandidateProfileChanged.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue()).isEqualTo(new CandidateProfileChanged(profile.id(), userId, 1, now));
        verify(profiles).flush();
        verify(profiles).saveAndFlush(profile);
    }

    @Test
    void rejectsDuplicateVocabularyAndInvalidDateOrderBeforeMutation() {
        UpdateCandidateProfileRequest valid = validRequest();
        UpdateCandidateProfileRequest invalid = new UpdateCandidateProfileRequest(
                valid.firstName(), valid.lastName(), valid.city(), valid.country(), valid.phone(), valid.headline(),
                valid.summary(), valid.totalExperienceYears(), valid.educationLevel(),
                List.of(valid.skills().getFirst(), new SkillInput(" spring   boot ", null, null)),
                List.of(new ExperienceInput("Developer", "Company", YearMonth.of(2025, 2),
                        YearMonth.of(2025, 1), false, null)), valid.education(), valid.certifications(),
                valid.languages(), valid.preferredJobTitles(), valid.preferredLocations(),
                valid.preferredWorkModes(), valid.preferredContractTypes(), valid.profileVisibility(), valid.version());

        assertThatThrownBy(() -> service.updateCurrent(userId, "CANDIDATE", invalid))
                .isInstanceOfSatisfying(CandidateRequestException.class, exception ->
                        assertThat(exception.fieldProblems()).extracting(CandidateRequestException.FieldProblem::code)
                                .contains("DUPLICATE", "INVALID_DATE_ORDER"));
        verifyNoInteractions(profiles, events);
    }

    @Test
    void rejectsOtherRolesAndDisabledCandidatesAtServiceBoundary() {
        assertThatThrownBy(() -> service.getCurrent(userId, "RECRUITER")).isInstanceOf(AccessDeniedException.class);
        when(users.findById(userId)).thenReturn(Optional.of(new UserAccount(userId, "Ada", "Lovelace",
                "ada@example.com", "hash", UserRole.CANDIDATE, false, now, 0, 0)));
        assertThatThrownBy(() -> service.getCurrent(userId, "CANDIDATE")).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(profiles);
    }

    @Test
    void enforcesExpectedAggregateVersion() {
        CandidateProfile profile = new CandidateProfile(userId, now);
        when(profiles.findByUserId(userId)).thenReturn(Optional.of(profile));
        UpdateCandidateProfileRequest request = withVersion(validRequest(), 3);
        assertThatThrownBy(() -> service.updateCurrent(userId, "CANDIDATE", request))
                .isInstanceOfSatisfying(ApiException.class, exception -> assertThat(exception.code()).isEqualTo("VERSION_CONFLICT"));
        verifyNoInteractions(skills, languages, events);
    }

    private UpdateCandidateProfileRequest validRequest() {
        return new UpdateCandidateProfileRequest(" Augusta ", " King ", "Casablanca", "MA", "+212600000000",
                "Backend Developer", "Builds reliable services.", new BigDecimal("2.50"), EducationLevel.BACHELOR,
                List.of(new SkillInput("  Spring   Boot ", ProficiencyLevel.ADVANCED, new BigDecimal("2.00"))),
                List.of(new ExperienceInput("Developer", "Example", YearMonth.of(2024, 1), null, true, "APIs")),
                List.of(new EducationInput("BSc", "Software Engineering", "Example University",
                        EducationLevel.BACHELOR, YearMonth.of(2020, 9), YearMonth.of(2024, 6))),
                List.of(new CertificationInput("Java Foundations", "Oracle", LocalDate.of(2024, 1, 1),
                        null, "https://example.com/credential")),
                List.of(new LanguageInput(" English ", LanguageLevel.ADVANCED)),
                List.of(" Backend Developer "), List.of(new LocationInput("Casablanca", "MA")),
                Set.of(WorkMode.HYBRID), Set.of(ContractType.FULL_TIME), ProfileVisibility.DISCOVERABLE, 0);
    }

    private static UpdateCandidateProfileRequest withVersion(UpdateCandidateProfileRequest value, long version) {
        return new UpdateCandidateProfileRequest(value.firstName(), value.lastName(), value.city(), value.country(),
                value.phone(), value.headline(), value.summary(), value.totalExperienceYears(), value.educationLevel(),
                value.skills(), value.experiences(), value.education(), value.certifications(), value.languages(),
                value.preferredJobTitles(), value.preferredLocations(), value.preferredWorkModes(),
                value.preferredContractTypes(), value.profileVisibility(), version);
    }
}
