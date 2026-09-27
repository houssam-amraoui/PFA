package com.recruitai.interview.service;

import com.recruitai.interview.api.CandidateResponse;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record InterviewQuery(UUID applicationId, UUID jobId, Set<CandidateResponse> responses,
        Instant from, Instant to, String sortField, String sortDirection, int page, int size) {}
