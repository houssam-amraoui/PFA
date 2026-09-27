package com.recruitai.job.service;

import com.recruitai.candidate.api.CandidateVocabulary;
import com.recruitai.candidate.api.VocabularyEntry;
import com.recruitai.company.api.CompanyDirectory;
import com.recruitai.company.api.CompanyMembershipReader;
import com.recruitai.company.api.CompanySummary;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobMatchingAccess;
import com.recruitai.job.api.JobStatus;
import com.recruitai.job.entity.Job;
import com.recruitai.job.repository.JobRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobMatchingSourceService implements JobMatchingAccess {
    private final JobRepository jobs;
    private final CompanyDirectory companies;
    private final CompanyMembershipReader memberships;
    private final CandidateVocabulary vocabulary;

    public JobMatchingSourceService(JobRepository jobs, CompanyDirectory companies,
            CompanyMembershipReader memberships, CandidateVocabulary vocabulary) {
        this.jobs = jobs; this.companies = companies; this.memberships = memberships; this.vocabulary = vocabulary;
    }

    @Override @Transactional(readOnly = true)
    public Optional<JobMatchSource> findById(UUID jobId) { return jobs.findById(jobId).flatMap(this::source); }

    @Override @Transactional(readOnly = true)
    public Optional<JobMatchSource> findEligible(UUID jobId, Instant now) {
        return jobs.findById(jobId).filter(job -> eligible(job, now)).flatMap(this::source);
    }

    @Override @Transactional(readOnly = true)
    public JobMatchSourcePage findEligible(Instant now, int page, int size) {
        var result = jobs.findByStatusOrderByIdAsc(JobStatus.PUBLISHED, PageRequest.of(page, size));
        var items = result.getContent().stream().filter(job -> eligible(job, now)).flatMap(job -> source(job).stream()).toList();
        return new JobMatchSourcePage(items, result.hasNext());
    }

    @Override @Transactional(readOnly = true)
    public Optional<JobMatchSource> findOwned(UUID jobId, UUID userId, String role) {
        var membership = memberships.findByUserId(userId).filter(item -> item.active() && item.role().name().equals(role));
        return membership.flatMap(member -> jobs.findById(jobId).filter(job -> job.companyId().equals(member.companyId())))
                .flatMap(this::source);
    }

    @Override @Transactional(readOnly = true)
    public Optional<JobMatchSource> findOwnedEligible(UUID jobId, UUID userId, String role, Instant now) {
        var membership = memberships.findByUserId(userId).filter(item -> item.active()
                && item.role().name().equals(role));
        return membership.flatMap(member -> jobs.findById(jobId)
                .filter(job -> job.companyId().equals(member.companyId()) && eligible(job, now))).flatMap(this::source);
    }

    private boolean eligible(Job job, Instant now) {
        if (job.status() != JobStatus.PUBLISHED || job.applicationDeadline() == null
                || !job.applicationDeadline().isAfter(now)) return false;
        return companies.findById(job.companyId()).map(company ->
                company.verificationStatus() == VerificationStatus.VERIFIED).orElse(false);
    }

    private Optional<JobMatchSource> source(Job job) {
        CompanySummary company = companies.findById(job.companyId()).orElse(null);
        if (company == null) return Optional.empty();
        var skillNames = vocabulary.findSkills(job.skills().stream().map(item -> item.skillId()).collect(java.util.stream.Collectors.toSet()));
        var languageNames = vocabulary.findLanguages(job.languages().stream().map(item -> item.languageId()).collect(java.util.stream.Collectors.toSet()));
        return Optional.of(new JobMatchSource(job.id(), job.companyId(), company.name(), company.logoUrl(), company.verificationStatus(),
                job.title(), job.description(), job.city(), job.country(), job.workMode(), job.contractType(),
                job.minimumExperienceYears(), job.educationLevel(), job.status(), job.applicationDeadline(),
                job.publishedAt(), job.contentRevision(), job.skills().stream().map(item -> {
                    VocabularyEntry name = skillNames.get(item.skillId());
                    if (name == null) throw new IllegalStateException("Missing skill vocabulary");
                    return new SkillRequirement(item.skillId(), name.displayName(), item.required(), item.weight());
                }).toList(), job.languages().stream().map(item -> {
                    VocabularyEntry name = languageNames.get(item.languageId());
                    if (name == null) throw new IllegalStateException("Missing language vocabulary");
                    return new LanguageRequirement(item.languageId(), name.displayName(), item.minimumLevel(), item.required());
                }).toList()));
    }
}
