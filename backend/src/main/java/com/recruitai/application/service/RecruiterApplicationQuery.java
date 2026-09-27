package com.recruitai.application.service;

import com.recruitai.application.api.ApplicationStatus;
import java.util.Set;
import java.util.UUID;

public record RecruiterApplicationQuery(Set<ApplicationStatus> statuses, UUID jobId, String q,
        String sortField, String sortDirection, int page, int size) {}
