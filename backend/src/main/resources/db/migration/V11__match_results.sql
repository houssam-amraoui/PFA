CREATE TABLE match_results (
    id uuid PRIMARY KEY,
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE RESTRICT,
    job_id uuid NOT NULL REFERENCES jobs(id) ON DELETE RESTRICT,
    source_analysis_id uuid NOT NULL,
    profile_revision bigint NOT NULL,
    job_revision bigint NOT NULL,
    provider varchar(100) NOT NULL,
    model varchar(200) NOT NULL,
    model_revision varchar(100) NOT NULL,
    dimensions integer NOT NULL,
    scoring_version varchar(100) NOT NULL,
    total_score numeric(5,2) NOT NULL,
    skill_score numeric(5,2),
    skill_applicable boolean NOT NULL,
    skill_weight numeric(12,10) NOT NULL,
    experience_score numeric(5,2),
    experience_applicable boolean NOT NULL,
    experience_weight numeric(12,10) NOT NULL,
    education_score numeric(5,2),
    education_applicable boolean NOT NULL,
    education_weight numeric(12,10) NOT NULL,
    location_score numeric(5,2),
    location_applicable boolean NOT NULL,
    location_weight numeric(12,10) NOT NULL,
    language_score numeric(5,2),
    language_applicable boolean NOT NULL,
    language_weight numeric(12,10) NOT NULL,
    semantic_score numeric(5,2),
    semantic_applicable boolean NOT NULL,
    semantic_weight numeric(12,10) NOT NULL,
    component_evidence jsonb NOT NULL,
    explanation text NOT NULL,
    calculated_at timestamptz NOT NULL,
    CONSTRAINT uq_match_results_candidate_job UNIQUE (candidate_profile_id, job_id),
    CONSTRAINT fk_match_result_source
        FOREIGN KEY (source_analysis_id, candidate_profile_id)
        REFERENCES cv_analyses(id, candidate_profile_id) ON DELETE RESTRICT,
    CHECK (profile_revision >= 0 AND job_revision >= 0),
    CHECK (dimensions > 0),
    CHECK (btrim(provider) <> '' AND btrim(model) <> '' AND btrim(model_revision) <> ''),
    CHECK (btrim(scoring_version) <> '' AND btrim(explanation) <> ''),
    CHECK (total_score BETWEEN 0 AND 100),
    CHECK (jsonb_typeof(component_evidence) = 'object'),
    CHECK ((skill_applicable AND skill_score IS NOT NULL AND skill_score BETWEEN 0 AND 100 AND skill_weight > 0 AND skill_weight <= 1)
        OR (NOT skill_applicable AND skill_score IS NULL AND skill_weight = 0)),
    CHECK ((experience_applicable AND experience_score IS NOT NULL AND experience_score BETWEEN 0 AND 100 AND experience_weight > 0 AND experience_weight <= 1)
        OR (NOT experience_applicable AND experience_score IS NULL AND experience_weight = 0)),
    CHECK ((education_applicable AND education_score IS NOT NULL AND education_score BETWEEN 0 AND 100 AND education_weight > 0 AND education_weight <= 1)
        OR (NOT education_applicable AND education_score IS NULL AND education_weight = 0)),
    CHECK ((location_applicable AND location_score IS NOT NULL AND location_score BETWEEN 0 AND 100 AND location_weight > 0 AND location_weight <= 1)
        OR (NOT location_applicable AND location_score IS NULL AND location_weight = 0)),
    CHECK ((language_applicable AND language_score IS NOT NULL AND language_score BETWEEN 0 AND 100 AND language_weight > 0 AND language_weight <= 1)
        OR (NOT language_applicable AND language_score IS NULL AND language_weight = 0)),
    CHECK (semantic_applicable AND semantic_score IS NOT NULL AND semantic_score BETWEEN 0 AND 100
        AND semantic_weight > 0 AND semantic_weight <= 1),
    CHECK (abs(skill_weight + experience_weight + education_weight + location_weight
        + language_weight + semantic_weight - 1.0) <= 0.000001)
);

CREATE TABLE match_skill_details (
    id uuid PRIMARY KEY,
    match_result_id uuid NOT NULL REFERENCES match_results(id) ON DELETE CASCADE,
    skill_id uuid NOT NULL REFERENCES skills(id) ON DELETE RESTRICT,
    skill_name varchar(100) NOT NULL,
    match_type varchar(32) NOT NULL,
    CONSTRAINT uq_match_skill_details_match_skill UNIQUE (match_result_id, skill_id),
    CHECK (btrim(skill_name) <> ''),
    CHECK (match_type IN ('MATCHED','MISSING_REQUIRED','MISSING_OPTIONAL'))
);

CREATE INDEX idx_match_results_candidate_ranking
    ON match_results(candidate_profile_id, total_score DESC, id ASC);
CREATE INDEX idx_match_results_job_ranking
    ON match_results(job_id, total_score DESC, id ASC);
CREATE INDEX idx_match_results_source ON match_results(source_analysis_id);
CREATE INDEX idx_match_skill_details_skill ON match_skill_details(skill_id);
