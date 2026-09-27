package com.recruitai.cv.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess;
import com.recruitai.candidate.api.CandidateAnalysisProfileAccess.*;
import com.recruitai.candidate.api.CandidateProfileCvAccess;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.Readiness;
import com.recruitai.common.exception.ApiException;
import com.recruitai.cv.api.CandidateAnalysisAdopted;
import com.recruitai.cv.dto.CvAnalysisResult;
import com.recruitai.cv.dto.CvDtos.*;
import com.recruitai.cv.dto.CvDtos;
import com.recruitai.cv.entity.CvAnalysis;
import com.recruitai.cv.entity.CvAnalysisStatus;
import com.recruitai.cv.repository.CvAnalysisRepository;
import com.recruitai.cv.repository.CvDocumentRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CvAnalysisTransactions {
    private static final List<CvAnalysisStatus> RUNNING = List.of(CvAnalysisStatus.PENDING, CvAnalysisStatus.PROCESSING);
    private final CvDocumentRepository documents;
    private final CvAnalysisRepository analyses;
    private final CandidateProfileCvAccess profileOwnership;
    private final CandidateAnalysisProfileAccess candidateProfiles;
    private final CvAnalysisResultParser parser;
    private final ObjectMapper mapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    CvAnalysisTransactions(CvDocumentRepository documents, CvAnalysisRepository analyses,
            CandidateProfileCvAccess profileOwnership, CandidateAnalysisProfileAccess candidateProfiles,
            CvAnalysisResultParser parser, ObjectMapper mapper, ApplicationEventPublisher events, Clock clock) {
        this.documents = documents;
        this.analyses = analyses;
        this.profileOwnership = profileOwnership;
        this.candidateProfiles = candidateProfiles;
        this.parser = parser;
        this.mapper = mapper;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    AnalysisReview review(UUID cvId, UUID requestedAnalysisId, UUID userId, String role) {
        var profile = profileOwnership.requireOwned(userId, role);
        var document = documents.findByIdAndCandidateProfileId(cvId, profile.id()).orElseThrow(CvAnalysisTransactions::notFound);
        if (document.deletionPendingAt() != null) throw deleting();
        CvAnalysis latest = requestedAnalysisId == null
                ? analyses.findFirstByCvDocumentIdOrderByAttemptNumberDesc(cvId).orElseThrow(CvAnalysisTransactions::notFound)
                : analyses.findByIdAndCvDocumentId(requestedAnalysisId, cvId).orElseThrow(CvAnalysisTransactions::notFound);
        CvAnalysis lastCompleted = analyses.findFirstByCvDocumentIdAndStatusOrderByAttemptNumberDesc(
                cvId, CvAnalysisStatus.COMPLETED).filter(item -> !item.id().equals(latest.id())).orElse(null);
        return new AnalysisReview(view(latest, profile.sourceAnalysisId()),
                lastCompleted == null ? null : view(lastCompleted, profile.sourceAnalysisId()),
                profile.version(), profile.sourceAnalysisId());
    }

    @Transactional
    AnalysisSummary createAttempt(UUID cvId, UUID userId, String role, long expectedVersion) {
        var profile = profileOwnership.lockOwned(userId, role);
        var document = documents.lockOwned(cvId, profile.id()).orElseThrow(CvAnalysisTransactions::notFound);
        if (document.deletionPendingAt() != null) throw deleting();
        if (document.version() != expectedVersion) throw version();
        if (analyses.existsByCvDocumentIdAndStatusIn(cvId, RUNNING)) throw inProgress();
        int attempt = analyses.findFirstByCvDocumentIdOrderByAttemptNumberDesc(cvId)
                .map(item -> item.attemptNumber() + 1).orElse(1);
        try {
            return summary(analyses.saveAndFlush(new CvAnalysis(cvId, profile.id(), attempt,
                    profile.version(), clock.instant())));
        } catch (DataIntegrityViolationException exception) {
            throw inProgress();
        }
    }

    @Transactional
    CandidateProfileSnapshot correct(UUID cvId, UUID userId, String role, CorrectionRequest request) {
        var profile = profileOwnership.lockOwned(userId, role, request.profileVersion());
        var document = documents.lockOwned(cvId, profile.id()).orElseThrow(CvAnalysisTransactions::notFound);
        if (document.deletionPendingAt() != null) throw deleting();
        CvAnalysis analysis = analyses.findByIdAndCvDocumentId(request.analysisId(), cvId)
                .orElseThrow(CvAnalysisTransactions::notFound);
        if (analysis.status() != CvAnalysisStatus.COMPLETED)
            throw new ApiException(HttpStatus.CONFLICT, "ANALYSIS_NOT_COMPLETED",
                    "Only a completed analysis can be adopted.");
        Instant now = clock.instant();
        ProfessionalData professional = professional(request.professional());
        AdoptionOutcome outcome = candidateProfiles.adoptReviewedAnalysis(profile.id(), userId, role,
                request.profileVersion(), analysis.id(), professional, now);
        analysis.recordReview(json(request.professional()), now);
        analyses.saveAndFlush(analysis);
        events.publishEvent(new CandidateAnalysisAdopted(profile.id(), analysis.id(), outcome.profileRevision(), now));
        return outcome.profile();
    }

    private AnalysisView view(CvAnalysis analysis, UUID sourceAnalysisId) {
        boolean completed = analysis.status() == CvAnalysisStatus.COMPLETED;
        ProfessionalInput result = completed ? (analysis.reviewedResult() == null
                ? professional(parser.parse(analysis.structuredResult())) : reviewed(analysis.reviewedResult())) : null;
        AnalysisFailure failure = analysis.status() == CvAnalysisStatus.FAILED
                ? new AnalysisFailure(analysis.errorCode(), analysis.errorMessage(), retryable(analysis.errorCode())) : null;
        boolean adopted = analysis.id().equals(sourceAnalysisId);
        CvDtos.ReadinessView readiness = new CvDtos.ReadinessView(adopted ? Readiness.PENDING : Readiness.NOT_READY,
                Readiness.NOT_READY, adopted ? "EMBEDDING_PENDING" : "ANALYSIS_NOT_ADOPTED", null);
        return new AnalysisView(analysis.id(), analysis.attemptNumber(), analysis.status().name(),
                analysis.createdAt(), analysis.startedAt(), analysis.completedAt(), analysis.cvDocumentId(),
                result, failure, analysis.importedProfileVersion(), readiness);
    }

    private ProfessionalInput professional(CvAnalysisResult result) {
        EducationLevel highest = result.education().stream().map(CvAnalysisResult.EducationResult::level)
                .filter(java.util.Objects::nonNull).max(Comparator.comparingInt(Enum::ordinal)).orElse(null);
        return new ProfessionalInput(result.suggestedJobTitle(), result.professionalSummary(), result.experienceYears(),
                highest, result.skills().stream().map(name -> new SkillInput(name, null, null)).toList(),
                result.experiences().stream().map(item -> new ExperienceInput(item.jobTitle(), item.companyName(),
                        item.startDate(), item.endDate(), item.current(), item.description())).toList(),
                result.education().stream().map(item -> new EducationInput(item.degree(), item.fieldOfStudy(),
                        item.institution(), item.level(), item.startDate(), item.endDate())).toList(),
                result.certifications().stream().map(item -> new CertificationInput(item.name(), item.issuer(),
                        item.issueDate(), item.expirationDate(), item.credentialUrl())).toList(),
                result.languages().stream().map(item -> new LanguageInput(item.name(), item.level())).toList());
    }

    private static ProfessionalData professional(ProfessionalInput value) {
        return new ProfessionalData(value.headline(), value.summary(), value.totalExperienceYears(), value.educationLevel(),
                value.skills().stream().map(item -> new SkillData(item.name(), item.proficiencyLevel(), item.yearsOfExperience())).toList(),
                value.experiences().stream().map(item -> new ExperienceData(item.jobTitle(), item.companyName(),
                        item.startDate(), item.endDate(), item.current(), item.description())).toList(),
                value.education().stream().map(item -> new EducationData(item.degree(), item.fieldOfStudy(),
                        item.institution(), item.level(), item.startDate(), item.endDate())).toList(),
                value.certifications().stream().map(item -> new CertificationData(item.name(), item.issuer(),
                        item.issueDate(), item.expirationDate(), item.credentialUrl())).toList(),
                value.languages().stream().map(item -> new LanguageData(item.name(), item.level())).toList());
    }

    private String json(ProfessionalInput value) {
        try { return mapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Validated correction could not be serialized"); }
    }
    private ProfessionalInput reviewed(String value) {
        try { return mapper.readValue(value, ProfessionalInput.class); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Stored reviewed analysis is invalid"); }
    }
    private static AnalysisSummary summary(CvAnalysis value) {
        return new AnalysisSummary(value.id(), value.attemptNumber(), value.status().name(),
                value.createdAt(), value.startedAt(), value.completedAt());
    }
    private static boolean retryable(String code) {
        return "PROVIDER_UNAVAILABLE".equals(code) || "PROVIDER_TIMEOUT".equals(code)
                || "PROCESSING_FAILED".equals(code) || "TEXT_EXTRACTION_FAILED".equals(code)
                || "PROCESSING_INTERRUPTED".equals(code);
    }
    private static ApiException notFound() { return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "CV analysis was not found."); }
    private static ApiException deleting() { return new ApiException(HttpStatus.CONFLICT, "CV_DELETING", "The CV is being deleted."); }
    private static ApiException version() { return new ApiException(HttpStatus.CONFLICT, "VERSION_CONFLICT", "The CV changed. Refresh before retrying."); }
    private static ApiException inProgress() { return new ApiException(HttpStatus.CONFLICT, "ANALYSIS_IN_PROGRESS", "This CV already has an analysis in progress."); }
}
