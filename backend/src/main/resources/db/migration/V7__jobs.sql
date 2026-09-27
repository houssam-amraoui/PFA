CREATE TABLE jobs (
    id uuid PRIMARY KEY,
    company_id uuid NOT NULL REFERENCES companies(id) ON DELETE RESTRICT,
    created_by_user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    title varchar(200) NOT NULL CHECK (btrim(title) <> ''),
    description text,
    city varchar(100),
    country char(2),
    work_mode varchar(20),
    contract_type varchar(32),
    minimum_experience_years numeric(4,2),
    education_level varchar(32),
    status varchar(20) NOT NULL DEFAULT 'DRAFT',
    application_deadline timestamptz,
    published_at timestamptz,
    content_revision bigint NOT NULL DEFAULT 0,
    moderation_action varchar(20),
    moderation_reason varchar(1000),
    moderated_by uuid REFERENCES users(id) ON DELETE RESTRICT,
    moderated_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    version bigint NOT NULL DEFAULT 0,
    CHECK (description IS NULL OR char_length(description) <= 10000),
    CHECK (city IS NULL OR btrim(city) <> ''),
    CHECK (city IS NULL OR country IS NOT NULL),
    CHECK (country IS NULL OR country ~ '^[A-Z]{2}$'),
    CHECK (work_mode IS NULL OR work_mode IN ('ONSITE','REMOTE','HYBRID')),
    CHECK (contract_type IS NULL OR contract_type IN ('FULL_TIME','PART_TIME','CONTRACT','INTERNSHIP','TEMPORARY')),
    CHECK (minimum_experience_years IS NULL OR minimum_experience_years BETWEEN 0 AND 80),
    CHECK (education_level IS NULL OR education_level IN ('NONE','SECONDARY','ASSOCIATE','BACHELOR','MASTER','DOCTORATE')),
    CHECK (status IN ('DRAFT','PUBLISHED','CLOSED','ARCHIVED')),
    CHECK (content_revision >= 0),
    CHECK (version >= 0),
    CHECK (status <> 'PUBLISHED' OR
           (description IS NOT NULL AND btrim(description) <> '' AND work_mode IS NOT NULL
            AND contract_type IS NOT NULL AND application_deadline IS NOT NULL AND published_at IS NOT NULL)),
    CHECK (status <> 'PUBLISHED' OR work_mode = 'REMOTE' OR (city IS NOT NULL AND country IS NOT NULL)),
    CHECK (moderation_action IS NULL OR moderation_action IN ('CLOSE','ARCHIVE')),
    CHECK ((moderation_action IS NULL AND moderation_reason IS NULL AND moderated_by IS NULL AND moderated_at IS NULL)
        OR (moderation_action IS NOT NULL AND moderation_reason IS NOT NULL
            AND moderated_by IS NOT NULL AND moderated_at IS NOT NULL))
);

CREATE INDEX idx_jobs_company_created ON jobs (company_id, created_at DESC, id ASC);
CREATE INDEX idx_jobs_company_status_created ON jobs (company_id, status, created_at DESC, id ASC);
CREATE INDEX idx_jobs_public_published ON jobs (published_at DESC, id ASC) WHERE status = 'PUBLISHED';
CREATE INDEX idx_jobs_public_deadline ON jobs (application_deadline, id ASC) WHERE status = 'PUBLISHED';

CREATE TABLE job_skills (
    job_id uuid NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    skill_id uuid NOT NULL REFERENCES skills(id) ON DELETE RESTRICT,
    required boolean NOT NULL,
    weight numeric(5,2) NOT NULL DEFAULT 1,
    PRIMARY KEY (job_id, skill_id),
    CHECK (weight > 0 AND weight <= 100)
);

CREATE INDEX idx_job_skills_reverse ON job_skills (skill_id, job_id);

CREATE TABLE job_languages (
    job_id uuid NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    language_id uuid NOT NULL REFERENCES languages(id) ON DELETE RESTRICT,
    minimum_level varchar(32) NOT NULL,
    required boolean NOT NULL,
    PRIMARY KEY (job_id, language_id),
    CHECK (minimum_level IN ('BEGINNER','INTERMEDIATE','ADVANCED','FLUENT','NATIVE'))
);

CREATE INDEX idx_job_languages_reverse ON job_languages (language_id, job_id);
