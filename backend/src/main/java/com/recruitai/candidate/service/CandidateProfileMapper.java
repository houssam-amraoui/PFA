package com.recruitai.candidate.service;

import com.recruitai.candidate.api.*;
import com.recruitai.candidate.dto.CandidateDtos.*;
import com.recruitai.candidate.entity.*;
import com.recruitai.user.api.UserAccount;
import java.time.YearMonth;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class CandidateProfileMapper {
    public CandidateProfileView toView(CandidateProfile profile, UserAccount user) {
        List<SkillView> skills = profile.skills().stream()
                .sorted(Comparator.comparing(item -> item.skill().displayName(), String.CASE_INSENSITIVE_ORDER))
                .map(item -> new SkillView(item.skill().id(), item.skill().displayName(), item.proficiencyLevel(),
                        item.yearsOfExperience(), item.source())).toList();
        List<LanguageView> languages = profile.languages().stream()
                .sorted(Comparator.comparing(item -> item.language().displayName(), String.CASE_INSENSITIVE_ORDER))
                .map(item -> new LanguageView(item.language().id(), item.language().displayName(), item.level())).toList();
        List<ExperienceView> experiences = profile.experiences().stream().map(item -> new ExperienceView(
                item.id(), item.jobTitle(), item.companyName(), YearMonth.from(item.startDate()),
                item.endDate() == null ? null : YearMonth.from(item.endDate()), item.current(), item.description())).toList();
        List<EducationView> education = profile.education().stream().map(item -> new EducationView(
                item.id(), item.degree(), item.fieldOfStudy(), item.institution(), item.level(),
                item.startDate() == null ? null : YearMonth.from(item.startDate()),
                item.endDate() == null ? null : YearMonth.from(item.endDate()))).toList();
        List<CertificationView> certifications = profile.certifications().stream().map(item -> new CertificationView(
                item.id(), item.name(), item.issuer(), item.issueDate(), item.expirationDate(), item.credentialUrl())).toList();
        List<String> titles = profile.preferredJobTitles().stream().map(PreferredTitle::displayTitle)
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();
        List<LocationView> locations = profile.preferredLocations().stream()
                .sorted(Comparator.comparing(PreferredLocation::country).thenComparing(PreferredLocation::cityKey))
                .map(item -> new LocationView(item.city(), item.country())).toList();
        ReadinessView readiness = new ReadinessView(Readiness.NOT_READY, Readiness.NOT_READY,
                "NO_ANALYZED_PROFILE", null);
        return new CandidateProfileView(profile.id(), profile.userId(), user.email(), user.firstName(), user.lastName(),
                profile.city(), profile.country(), profile.phone(), profile.headline(), profile.summary(),
                profile.totalExperienceYears(), profile.educationLevel(), skills, experiences, education,
                certifications, languages, titles, locations, profile.preferredWorkModes(),
                profile.preferredContractTypes(), profile.profileVisibility(), profile.version(), null,
                profile.sourceAnalysisId(), readiness, profile.updatedAt());
    }
}
