package com.recruitai.job.service;

import com.recruitai.candidate.api.CandidateVocabulary;
import com.recruitai.candidate.api.VocabularyEntry;
import com.recruitai.common.exception.ApiException;
import com.recruitai.job.api.JobEmbeddingAccess;
import com.recruitai.job.api.JobStatus;
import com.recruitai.job.entity.Job;
import com.recruitai.job.entity.JobLanguage;
import com.recruitai.job.entity.JobSkill;
import com.recruitai.job.repository.JobRepository;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobEmbeddingSourceService implements JobEmbeddingAccess {
    private final JobRepository jobs;
    private final CandidateVocabulary vocabulary;

    public JobEmbeddingSourceService(JobRepository jobs, CandidateVocabulary vocabulary) {
        this.jobs = jobs;
        this.vocabulary = vocabulary;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EmbeddingSource> findEmbeddingSource(UUID jobId) {
        return jobs.findById(jobId).filter(job -> job.status() == JobStatus.PUBLISHED).map(this::source);
    }

    @Override
    @Transactional(readOnly = true)
    public EmbeddingSourcePage findEmbeddingSources(int page, int size) {
        var jobsPage = jobs.findByStatusOrderByIdAsc(JobStatus.PUBLISHED,
                org.springframework.data.domain.PageRequest.of(page, size));
        return new EmbeddingSourcePage(jobsPage.getContent().stream().map(this::source).toList(),
                jobsPage.hasNext());
    }

    @Override
    @Transactional(readOnly = true)
    public EmbeddingSource requireEmbeddingSource(UUID jobId, long contentRevision) {
        return current(jobs.findById(jobId).orElseThrow(JobEmbeddingSourceService::notFound), contentRevision);
    }

    @Override
    @Transactional
    public EmbeddingSource lockEmbeddingSource(UUID jobId, long contentRevision) {
        return current(jobs.lockById(jobId).orElseThrow(JobEmbeddingSourceService::notFound), contentRevision);
    }

    private EmbeddingSource current(Job job, long contentRevision) {
        if (job.status() != JobStatus.PUBLISHED || job.contentRevision() != contentRevision)
            throw new ApiException(HttpStatus.CONFLICT, "STALE_EMBEDDING_SOURCE", "The job changed.");
        return source(job);
    }

    private EmbeddingSource source(Job job) {
        var skillIds = job.skills().stream().map(JobSkill::skillId).collect(java.util.stream.Collectors.toSet());
        var languageIds = job.languages().stream().map(JobLanguage::languageId).collect(java.util.stream.Collectors.toSet());
        var skills = vocabulary.findSkills(skillIds);
        var languages = vocabulary.findLanguages(languageIds);
        var skillRequirements = job.skills().stream()
                .map(item -> new SkillRequirement(required(skills.get(item.skillId())).displayName(),
                        item.required(), item.weight()))
                .sorted(Comparator.comparing(SkillRequirement::name, String.CASE_INSENSITIVE_ORDER)).toList();
        var languageRequirements = job.languages().stream()
                .map(item -> new LanguageRequirement(required(languages.get(item.languageId())).displayName(),
                        item.minimumLevel(), item.required()))
                .sorted(Comparator.comparing(LanguageRequirement::name, String.CASE_INSENSITIVE_ORDER)).toList();
        return new EmbeddingSource(job.id(), job.contentRevision(), job.title(), job.description(),
                job.city(), job.country(), job.workMode(), job.contractType(),
                job.minimumExperienceYears(), job.educationLevel(), job.applicationDeadline(),
                skillRequirements, languageRequirements);
    }

    private static VocabularyEntry required(VocabularyEntry value) {
        if (value == null) throw new IllegalStateException("Missing job vocabulary");
        return value;
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Job was not found.");
    }
}
