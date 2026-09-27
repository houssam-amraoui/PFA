package com.recruitai.candidate.entity;

import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

@Embeddable
public record CandidateSkillId(UUID candidateProfileId, UUID skillId) implements Serializable {}
