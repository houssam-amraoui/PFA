ALTER TABLE match_results
    DROP COLUMN provider,
    DROP COLUMN model,
    DROP COLUMN model_revision,
    DROP COLUMN dimensions,
    DROP COLUMN semantic_score,
    DROP COLUMN semantic_applicable,
    DROP COLUMN semantic_weight;

WITH applicable_weights AS (
    SELECT id,
           (CASE WHEN skill_applicable THEN 0.50 ELSE 0 END
            + CASE WHEN experience_applicable THEN 0.22 ELSE 0 END
            + CASE WHEN education_applicable THEN 0.11 ELSE 0 END
            + CASE WHEN location_applicable THEN 0.11 ELSE 0 END
            + CASE WHEN language_applicable THEN 0.06 ELSE 0 END) AS denominator
    FROM match_results
)
UPDATE match_results result
SET skill_weight = CASE WHEN skill_applicable THEN 0.50 / weights.denominator ELSE 0 END,
    experience_weight = CASE WHEN experience_applicable THEN 0.22 / weights.denominator ELSE 0 END,
    education_weight = CASE WHEN education_applicable THEN 0.11 / weights.denominator ELSE 0 END,
    location_weight = CASE WHEN location_applicable THEN 0.11 / weights.denominator ELSE 0 END,
    language_weight = CASE WHEN language_applicable THEN 0.06 / weights.denominator ELSE 0 END,
    total_score = round((
        coalesce(skill_score, 0) * CASE WHEN skill_applicable THEN 0.50 ELSE 0 END
        + coalesce(experience_score, 0) * CASE WHEN experience_applicable THEN 0.22 ELSE 0 END
        + coalesce(education_score, 0) * CASE WHEN education_applicable THEN 0.11 ELSE 0 END
        + coalesce(location_score, 0) * CASE WHEN location_applicable THEN 0.11 ELSE 0 END
        + coalesce(language_score, 0) * CASE WHEN language_applicable THEN 0.06 ELSE 0 END
    ) / weights.denominator, 2),
    scoring_version = 'v2',
    component_evidence = component_evidence - 'semantic',
    explanation = regexp_replace(explanation, ' Semantic similarity: [0-9]+(\.[0-9]+)?%\.', '', 'g'),
    calculated_at = now()
FROM applicable_weights weights
WHERE result.id = weights.id AND weights.denominator > 0;

DROP TABLE candidate_embeddings;
DROP TABLE job_embeddings;

DROP EXTENSION IF EXISTS vector;
