package com.recruitai.job.service;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.WorkMode;
import com.recruitai.job.api.JobStatus;
import java.util.Set;

public record CompanyJobQuery(String q, Set<JobStatus> statuses,
        Set<WorkMode> workModes, Set<ContractType> contractTypes,
        String sortField, String sortDirection, int page, int size) {}
