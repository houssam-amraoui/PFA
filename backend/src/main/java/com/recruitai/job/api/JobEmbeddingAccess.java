package com.recruitai.job.api;

import com.recruitai.candidate.api.ContractType;
import com.recruitai.candidate.api.EducationLevel;
import com.recruitai.candidate.api.LanguageLevel;
import com.recruitai.candidate.api.WorkMode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Narrow immutable job-module contract used by matching embedding work. */
public interface JobEmbeddingAccess {
    Optional<EmbeddingSource> findEmbeddingSource(UUID jobId);
    EmbeddingSourcePage findEmbeddingSources(int page, int size);
    EmbeddingSource requireEmbeddingSource(UUID jobId, long contentRevision);
    EmbeddingSource lockEmbeddingSource(UUID jobId, long contentRevision);

    record EmbeddingSource(UUID jobId, long contentRevision, String title, String description,
            String city, String country, WorkMode workMode, ContractType contractType,
            BigDecimal minimumExperienceYears, EducationLevel educationLevel,
            Instant applicationDeadline, List<SkillRequirement> skills,
            List<LanguageRequirement> languages) {}
    record EmbeddingSourcePage(List<EmbeddingSource> items, boolean hasNext) {}
    record SkillRequirement(String name, boolean required, BigDecimal weight) {}
    record LanguageRequirement(String name, LanguageLevel minimumLevel, boolean required) {}
}
