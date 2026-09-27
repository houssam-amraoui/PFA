package com.recruitai.cv.service;

import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess.*;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.cv.api.CandidateAnalysisAdopted;
import com.recruitai.cv.dto.CvAnalysisResult;
import com.recruitai.cv.entity.CvAnalysisStatus;
import com.recruitai.cv.repository.CvAnalysisRepository;
import com.recruitai.cv.repository.CvDocumentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CvInitialAnalysisImporter {
    private final CvAnalysisRepository analyses;
    private final CvDocumentRepository documents;
    private final CandidateAnalysisProfileAccess profiles;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    CvInitialAnalysisImporter(CvAnalysisRepository analyses, CvDocumentRepository documents,
            CandidateAnalysisProfileAccess profiles, ApplicationEventPublisher events, Clock clock) {
        this.analyses = analyses; this.documents = documents; this.profiles = profiles;
        this.events = events; this.clock = clock;
    }

    @Transactional
    boolean importIfEligible(UUID analysisId, CvAnalysisResult result) {
        var snapshot = analyses.findById(analysisId).orElse(null);
        if (snapshot == null || snapshot.status() != CvAnalysisStatus.COMPLETED) return false;
        Instant now = clock.instant();
        var adopted = profiles.tryAdoptInitialAnalysis(snapshot.candidateProfileId(),
                snapshot.capturedProfileVersion(), snapshot.id(), professional(result), now);
        if (adopted.isEmpty()) return false;
        var document = documents.lockById(snapshot.cvDocumentId()).orElse(null);
        if (document == null || document.deletionPendingAt() != null)
            throw new IllegalStateException("Completed analysis source is no longer active");
        var current = analyses.lockById(analysisId).orElseThrow();
        if (current.status() != CvAnalysisStatus.COMPLETED
                || !current.candidateProfileId().equals(snapshot.candidateProfileId()))
            throw new IllegalStateException("Completed analysis changed during profile import");
        InitialAdoption outcome = adopted.get();
        current.recordInitialImport(outcome.profileVersion());
        analyses.saveAndFlush(current);
        events.publishEvent(new CandidateAnalysisAdopted(snapshot.candidateProfileId(), analysisId,
                outcome.profileRevision(), now));
        return true;
    }

    private static ProfessionalData professional(CvAnalysisResult result) {
        EducationLevel highest = result.education().stream().map(CvAnalysisResult.EducationResult::level)
                .filter(java.util.Objects::nonNull).max(Comparator.comparingInt(Enum::ordinal)).orElse(null);
        return new ProfessionalData(result.suggestedJobTitle(), result.professionalSummary(), result.experienceYears(), highest,
                result.skills().stream().map(name -> new SkillData(name, null, null)).toList(),
                result.experiences().stream().map(item -> new ExperienceData(item.jobTitle(), item.companyName(),
                        item.startDate(), item.endDate(), item.current(), item.description())).toList(),
                result.education().stream().map(item -> new EducationData(item.degree(), item.fieldOfStudy(),
                        item.institution(), item.level(), item.startDate(), item.endDate())).toList(),
                result.certifications().stream().map(item -> new CertificationData(item.name(), item.issuer(),
                        item.issueDate(), item.expirationDate(), item.credentialUrl())).toList(),
                result.languages().stream().map(item -> new LanguageData(item.name(), item.level())).toList());
    }
}
