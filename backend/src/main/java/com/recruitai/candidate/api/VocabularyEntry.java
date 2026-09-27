package com.recruitai.candidate.api;

import java.util.UUID;

public record VocabularyEntry(UUID id, String normalizedName, String displayName) {}
