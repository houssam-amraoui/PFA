package com.recruitai.candidate.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

@Embeddable
public record CandidateLanguageId(UUID candidateProfileId, UUID languageId) implements Serializable {}
