package com.recruitai.cv.service;

import java.util.Set;

public record CvListQuery(Set<String> analysisStatuses, Boolean primary,
                          String sortField, String sortDirection, int page, int size) {}
