package com.recruitai.job.service;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.WorkMode;
import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

public record PublicJobQuery(String q, Set<WorkMode> workModes,
        Set<ContractType> contractTypes, Set<String> skills, String city,
        String country, UUID companyId, BigDecimal minExperience,
        BigDecimal maxExperience, Set<EducationLevel> educationLevels,
        String sortField, String sortDirection, int page, int size) {}
