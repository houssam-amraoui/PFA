package com.recruitai.job.service;

import com.recruitai.common.exception.ApiException;
import com.recruitai.company.api.CompanyDirectory;
import com.recruitai.company.api.CompanySummary;
import com.recruitai.company.api.VerificationStatus;
import com.recruitai.job.api.JobApplicationAccess;
import com.recruitai.job.api.JobStatus;
import com.recruitai.job.entity.Job;
import com.recruitai.job.repository.JobRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobApplicationService implements JobApplicationAccess {
    private final JobRepository jobs;
    private final CompanyDirectory companies;

    public JobApplicationService(JobRepository jobs, CompanyDirectory companies) {
        this.jobs = jobs;
        this.companies = companies;
    }

    @Override
    @Transactional
    public ApplicationJob lockEligibleForSubmission(UUID jobId, Instant now) {
        UUID companyId = jobs.findCompanyIdById(jobId).orElseThrow(JobApplicationService::notFound);
        CompanySummary company = companies.lockById(companyId).orElseThrow(JobApplicationService::notFound);
        Job job = jobs.lockById(jobId).orElseThrow(JobApplicationService::notFound);
        if (!job.companyId().equals(company.id())) throw notFound();
        if (job.status() != JobStatus.PUBLISHED)
            throw conflict("JOB_UNAVAILABLE", "The job is not accepting applications.");
        if (company.verificationStatus() != VerificationStatus.VERIFIED)
            throw conflict("COMPANY_NOT_VERIFIED", "The company is not verified.");
        if (job.applicationDeadline() == null || !job.applicationDeadline().isAfter(now))
            throw conflict("DEADLINE_PASSED", "The application deadline has passed.");
        return snapshot(job, company);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, ApplicationJob> findByIds(Collection<UUID> jobIds) {
        if (jobIds.isEmpty()) return Map.of();
        Map<UUID, Job> jobMap = jobs.findAllById(jobIds).stream()
                .collect(Collectors.toMap(Job::id, Function.identity()));
        Map<UUID, CompanySummary> companyMap = companies.findByIds(jobMap.values().stream()
                .map(Job::companyId).collect(Collectors.toSet()));
        return jobMap.values().stream().map(job -> {
            CompanySummary company = companyMap.get(job.companyId());
            if (company == null) throw new IllegalStateException("Application references missing company");
            return snapshot(job, company);
        }).collect(Collectors.toUnmodifiableMap(ApplicationJob::id, Function.identity()));
    }

    private static ApplicationJob snapshot(Job job, CompanySummary company) {
        return new ApplicationJob(job.id(), job.companyId(), job.title(), company.name());
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Job was not found.");
    }

    private static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }
}
