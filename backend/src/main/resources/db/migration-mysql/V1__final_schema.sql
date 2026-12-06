-- MySQL 8.4 final-state baseline. PostgreSQL migrations remain archived in db/migration and are not loaded.
SET time_zone = '+00:00';

CREATE TABLE users (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    first_name varchar(100) NOT NULL CHECK (TRIM(first_name) <> ''),
    last_name varchar(100) NOT NULL CHECK (TRIM(last_name) <> ''),
    email varchar(254) NOT NULL UNIQUE CHECK (email = lower(TRIM(email))),
    password_hash varchar(255) NOT NULL,
    role varchar(32) NOT NULL CHECK (role IN ('CANDIDATE','RECRUITER','COMPANY_ADMIN','PLATFORM_ADMIN')),
    enabled BOOLEAN NOT NULL DEFAULT true,
    email_verified_at DATETIME(6),
    security_version bigint NOT NULL DEFAULT 0 CHECK (security_version >= 0),
    terms_version varchar(100) NOT NULL,
    terms_accepted_at DATETIME(6) NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0)
);

CREATE INDEX idx_users_created ON users (created_at DESC, id ASC);
CREATE INDEX idx_users_role_enabled_created ON users (role, enabled, created_at DESC, id ASC);

CREATE TABLE auth_sessions (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6),
    revocation_reason varchar(100),
    CHECK (expires_at > created_at)
);

CREATE INDEX idx_auth_sessions_user_created ON auth_sessions (user_id, created_at DESC);
CREATE INDEX idx_auth_sessions_expires ON auth_sessions (expires_at);

CREATE TABLE refresh_tokens (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    session_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES auth_sessions(id) ON DELETE RESTRICT,
    token_hash BINARY(32) NOT NULL UNIQUE CHECK (octet_length(token_hash) = 32),
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6),
    revoked_at DATETIME(6),
    CHECK (expires_at > created_at)
);

CREATE INDEX idx_refresh_tokens_session_created ON refresh_tokens (session_id, created_at DESC);
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens (expires_at);

CREATE TABLE account_tokens (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    purpose varchar(32) NOT NULL CHECK (purpose IN ('PASSWORD_RESET','EMAIL_VERIFICATION')),
    token_hash BINARY(32) NOT NULL UNIQUE CHECK (octet_length(token_hash) = 32),
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6),
    revoked_at DATETIME(6),
    CHECK (expires_at > created_at)
);

CREATE INDEX idx_account_tokens_user_purpose_created ON account_tokens (user_id, purpose, created_at DESC);
CREATE INDEX idx_account_tokens_expires ON account_tokens (expires_at);

CREATE TABLE candidate_profiles (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
    city varchar(100),
    country char(2),
    phone varchar(30),
    headline varchar(200),
    summary text,
    total_experience_years DECIMAL(4,2),
    education_level varchar(32),
    profile_visibility varchar(20) NOT NULL DEFAULT 'PRIVATE',
    source_analysis_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    profile_revision bigint NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version bigint NOT NULL DEFAULT 0,
    CHECK (city IS NULL OR country IS NOT NULL),
    CHECK (country IS NULL OR country REGEXP '^[A-Z]{2}$'),
    CHECK (phone IS NULL OR char_length(phone) <= 30),
    CHECK (summary IS NULL OR char_length(summary) <= 5000),
    CHECK (total_experience_years IS NULL OR total_experience_years BETWEEN 0 AND 80),
    CHECK (education_level IS NULL OR education_level IN ('NONE','SECONDARY','ASSOCIATE','BACHELOR','MASTER','DOCTORATE')),
    CHECK (profile_visibility IN ('PRIVATE','DISCOVERABLE')),
    CHECK (profile_revision >= 0),
    CHECK (version >= 0)
);


CREATE TABLE skills (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    normalized_name varchar(100) NOT NULL UNIQUE,
    display_name varchar(100) NOT NULL,
    CHECK (normalized_name = lower(TRIM(normalized_name)) AND normalized_name <> ''),
    CHECK (TRIM(display_name) <> '')
);

CREATE TABLE languages (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    normalized_name varchar(100) NOT NULL UNIQUE,
    display_name varchar(100) NOT NULL,
    CHECK (normalized_name = lower(TRIM(normalized_name)) AND normalized_name <> ''),
    CHECK (TRIM(display_name) <> '')
);

CREATE TABLE candidate_skills (
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    skill_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES skills(id) ON DELETE RESTRICT,
    proficiency_level varchar(32),
    years_of_experience DECIMAL(4,2),
    source varchar(20) NOT NULL,
    PRIMARY KEY (candidate_profile_id, skill_id),
    CHECK (proficiency_level IS NULL OR proficiency_level IN ('BEGINNER','INTERMEDIATE','ADVANCED','EXPERT')),
    CHECK (years_of_experience IS NULL OR years_of_experience BETWEEN 0 AND 80),
    CHECK (source IN ('MANUAL','AI_REVIEWED','AI'))
);
CREATE INDEX idx_candidate_skills_reverse ON candidate_skills (skill_id, candidate_profile_id);

CREATE TABLE candidate_languages (
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    language_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES languages(id) ON DELETE RESTRICT,
    level varchar(32) NOT NULL,
    PRIMARY KEY (candidate_profile_id, language_id),
    CHECK (level IN ('BEGINNER','INTERMEDIATE','ADVANCED','FLUENT','NATIVE'))
);
CREATE INDEX idx_candidate_languages_reverse ON candidate_languages (language_id, candidate_profile_id);

CREATE TABLE experiences (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    job_title varchar(200) NOT NULL CHECK (TRIM(job_title) <> ''),
    company_name varchar(200) NOT NULL CHECK (TRIM(company_name) <> ''),
    start_date date NOT NULL,
    end_date date,
    current BOOLEAN NOT NULL,
    description text,
    position integer NOT NULL,
    CHECK (DAY(start_date) = 1),
    CHECK (end_date IS NULL OR DAY(end_date) = 1),
    CHECK (end_date IS NULL OR end_date >= start_date),
    CHECK (current = (end_date IS NULL)),
    CHECK (description IS NULL OR char_length(description) <= 10000),
    CHECK (position >= 0)
);
CREATE INDEX idx_experiences_profile_position ON experiences (candidate_profile_id, position, id);

CREATE TABLE education (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    degree varchar(200) NOT NULL CHECK (TRIM(degree) <> ''),
    field_of_study varchar(200),
    institution varchar(200) NOT NULL CHECK (TRIM(institution) <> ''),
    level varchar(32),
    start_date date,
    end_date date,
    position integer NOT NULL,
    CHECK (level IS NULL OR level IN ('NONE','SECONDARY','ASSOCIATE','BACHELOR','MASTER','DOCTORATE')),
    CHECK (start_date IS NULL OR DAY(start_date) = 1),
    CHECK (end_date IS NULL OR DAY(end_date) = 1),
    CHECK (start_date IS NULL OR end_date IS NULL OR end_date >= start_date),
    CHECK (position >= 0)
);
CREATE INDEX idx_education_profile_position ON education (candidate_profile_id, position, id);

CREATE TABLE certifications (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    name varchar(200) NOT NULL CHECK (TRIM(name) <> ''),
    issuer varchar(200),
    issue_date date,
    expiration_date date,
    credential_url varchar(2048),
    position integer NOT NULL,
    CHECK (issue_date IS NULL OR expiration_date IS NULL OR expiration_date >= issue_date),
    CHECK (position >= 0)
);
CREATE INDEX idx_certifications_profile_position ON certifications (candidate_profile_id, position, id);

CREATE TABLE candidate_preferred_titles (
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    normalized_title varchar(200) NOT NULL,
    display_title varchar(200) NOT NULL CHECK (TRIM(display_title) <> ''),
    PRIMARY KEY (candidate_profile_id, normalized_title),
    CHECK (normalized_title = lower(TRIM(normalized_title)) AND normalized_title <> '')
);

CREATE TABLE candidate_preferred_locations (
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    country char(2) NOT NULL CHECK (country REGEXP '^[A-Z]{2}$'),
    city_key varchar(100) NOT NULL,
    city varchar(100),
    PRIMARY KEY (candidate_profile_id, country, city_key),
    CHECK (city_key = lower(TRIM(city_key))),
    CHECK ((city IS NULL AND city_key = '') OR (city IS NOT NULL AND city_key <> ''))
);

CREATE TABLE candidate_preferred_work_modes (
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    work_mode varchar(20) NOT NULL CHECK (work_mode IN ('ONSITE','REMOTE','HYBRID')),
    PRIMARY KEY (candidate_profile_id, work_mode)
);

CREATE TABLE candidate_preferred_contract_types (
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    contract_type varchar(32) NOT NULL CHECK (contract_type IN ('FULL_TIME','PART_TIME','CONTRACT','INTERNSHIP','TEMPORARY')),
    PRIMARY KEY (candidate_profile_id, contract_type)
);

CREATE TABLE companies (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    name varchar(200) NOT NULL CHECK (TRIM(name) <> ''),
    description text,
    industry varchar(200),
    website varchar(2048),
    city varchar(100),
    country char(2),
    logo_path varchar(1024),
    verification_status varchar(20) NOT NULL DEFAULT 'PENDING',
    verification_reason varchar(1000),
    verification_decided_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin REFERENCES users(id) ON DELETE RESTRICT,
    verification_decided_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version bigint NOT NULL DEFAULT 0,
    CHECK (description IS NULL OR char_length(description) <= 10000),
    CHECK (industry IS NULL OR TRIM(industry) <> ''),
    CHECK (website IS NULL OR TRIM(website) <> ''),
    CHECK (city IS NULL OR TRIM(city) <> ''),
    CHECK (city IS NULL OR country IS NOT NULL),
    CHECK (country IS NULL OR country REGEXP '^[A-Z]{2}$'),
    CHECK (verification_status IN ('PENDING','VERIFIED','REJECTED')),
    CHECK (verification_reason IS NULL OR TRIM(verification_reason) <> ''),
    CHECK (verification_status <> 'REJECTED' OR verification_reason IS NOT NULL),
    CHECK (version >= 0)
);

CREATE INDEX idx_companies_verification_created
    ON companies (verification_status, created_at DESC, id ASC);

CREATE TABLE company_memberships (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
    company_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES companies(id) ON DELETE RESTRICT,
    membership_role varchar(32) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT true,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version bigint NOT NULL DEFAULT 0,
    CHECK (membership_role IN ('RECRUITER','COMPANY_ADMIN')),
    CHECK (version >= 0)
);

CREATE INDEX idx_company_memberships_company_active_created
    ON company_memberships (company_id, active, created_at DESC, id ASC);

CREATE TABLE company_invitations (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    company_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES companies(id) ON DELETE RESTRICT,
    email varchar(254) NOT NULL CHECK (email = lower(TRIM(email))),
    token_hash BINARY(32) NOT NULL UNIQUE CHECK (octet_length(token_hash) = 32),
    invited_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status varchar(20) NOT NULL DEFAULT 'PENDING',
    expires_at DATETIME(6) NOT NULL,
    accepted_at DATETIME(6),
    accepted_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin REFERENCES users(id) ON DELETE RESTRICT,
    revoked_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CHECK (status IN ('PENDING','ACCEPTED','EXPIRED','REVOKED')),
    CHECK (expires_at > created_at),
    CHECK ((status = 'ACCEPTED') = (accepted_at IS NOT NULL AND accepted_by IS NOT NULL)),
    CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL))
);

CREATE INDEX idx_company_invitations_company_created
    ON company_invitations (company_id, created_at DESC, id ASC);

CREATE TABLE jobs (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    company_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES companies(id) ON DELETE RESTRICT,
    created_by_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    title varchar(200) NOT NULL CHECK (TRIM(title) <> ''),
    description text,
    city varchar(100),
    country char(2),
    work_mode varchar(20),
    contract_type varchar(32),
    minimum_experience_years DECIMAL(4,2),
    education_level varchar(32),
    status varchar(20) NOT NULL DEFAULT 'DRAFT',
    application_deadline DATETIME(6),
    published_at DATETIME(6),
    content_revision bigint NOT NULL DEFAULT 0,
    moderation_action varchar(20),
    moderation_reason varchar(1000),
    moderated_by CHAR(36) CHARACTER SET ascii COLLATE ascii_bin REFERENCES users(id) ON DELETE RESTRICT,
    moderated_at DATETIME(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version bigint NOT NULL DEFAULT 0,
    CHECK (description IS NULL OR char_length(description) <= 10000),
    CHECK (city IS NULL OR TRIM(city) <> ''),
    CHECK (city IS NULL OR country IS NOT NULL),
    CHECK (country IS NULL OR country REGEXP '^[A-Z]{2}$'),
    CHECK (work_mode IS NULL OR work_mode IN ('ONSITE','REMOTE','HYBRID')),
    CHECK (contract_type IS NULL OR contract_type IN ('FULL_TIME','PART_TIME','CONTRACT','INTERNSHIP','TEMPORARY')),
    CHECK (minimum_experience_years IS NULL OR minimum_experience_years BETWEEN 0 AND 80),
    CHECK (education_level IS NULL OR education_level IN ('NONE','SECONDARY','ASSOCIATE','BACHELOR','MASTER','DOCTORATE')),
    CHECK (status IN ('DRAFT','PUBLISHED','CLOSED','ARCHIVED')),
    CHECK (content_revision >= 0),
    CHECK (version >= 0),
    CHECK (status <> 'PUBLISHED' OR
           (description IS NOT NULL AND TRIM(description) <> '' AND work_mode IS NOT NULL
            AND contract_type IS NOT NULL AND application_deadline IS NOT NULL AND published_at IS NOT NULL)),
    CHECK (status <> 'PUBLISHED' OR work_mode = 'REMOTE' OR (city IS NOT NULL AND country IS NOT NULL)),
    CHECK (moderation_action IS NULL OR moderation_action IN ('CLOSE','ARCHIVE')),
    CHECK ((moderation_action IS NULL AND moderation_reason IS NULL AND moderated_by IS NULL AND moderated_at IS NULL)
        OR (moderation_action IS NOT NULL AND moderation_reason IS NOT NULL
            AND moderated_by IS NOT NULL AND moderated_at IS NOT NULL))
);

CREATE INDEX idx_jobs_company_created ON jobs (company_id, created_at DESC, id ASC);
CREATE INDEX idx_jobs_company_status_created ON jobs (company_id, status, created_at DESC, id ASC);

CREATE TABLE job_skills (
    job_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    skill_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES skills(id) ON DELETE RESTRICT,
    required BOOLEAN NOT NULL,
    weight DECIMAL(5,2) NOT NULL DEFAULT 1,
    PRIMARY KEY (job_id, skill_id),
    CHECK (weight > 0 AND weight <= 100)
);

CREATE INDEX idx_job_skills_reverse ON job_skills (skill_id, job_id);

CREATE TABLE job_languages (
    job_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    language_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES languages(id) ON DELETE RESTRICT,
    minimum_level varchar(32) NOT NULL,
    required BOOLEAN NOT NULL,
    PRIMARY KEY (job_id, language_id),
    CHECK (minimum_level IN ('BEGINNER','INTERMEDIATE','ADVANCED','FLUENT','NATIVE'))
);

CREATE INDEX idx_job_languages_reverse ON job_languages (language_id, job_id);

CREATE TABLE cv_documents (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE RESTRICT,
    original_filename varchar(255) NOT NULL,
    stored_filename varchar(255) NOT NULL UNIQUE,
    storage_key varchar(1024) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    mime_type varchar(100) NOT NULL,
    size_bytes bigint NOT NULL,
    primary_cv BOOLEAN NOT NULL DEFAULT false,
    uploaded_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deletion_pending_at DATETIME(6),
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (id, candidate_profile_id),
    CHECK (TRIM(original_filename) <> ''),
    CHECK (TRIM(stored_filename) <> ''),
    CHECK (TRIM(storage_key) <> ''),
    CHECK (mime_type IN ('application/pdf',
        'application/vnd.openxmlformats-officedocument.wordprocessingml.document')),
    CHECK (size_bytes > 0),
    CHECK (deletion_pending_at IS NULL OR primary_cv = false),
    CHECK (version >= 0)
);

CREATE INDEX idx_cv_documents_profile_uploaded
    ON cv_documents(candidate_profile_id, uploaded_at DESC, id ASC);

CREATE TABLE audit_records (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    actor_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin REFERENCES users(id) ON DELETE RESTRICT,
    action varchar(100) NOT NULL,
    target_type varchar(50) NOT NULL,
    target_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    occurred_at DATETIME(6) NOT NULL,
    correlation_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    metadata JSON NOT NULL DEFAULT (JSON_OBJECT()),
    CHECK (TRIM(action) <> ''),
    CHECK (TRIM(target_type) <> ''),
    CHECK (JSON_TYPE(metadata) = 'OBJECT')
);

CREATE INDEX idx_audit_records_target
    ON audit_records(target_type, target_id, occurred_at DESC, id ASC);
CREATE INDEX idx_audit_records_actor
    ON audit_records(actor_user_id, occurred_at DESC, id ASC);

CREATE TABLE cv_analyses (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    cv_document_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    attempt_number integer NOT NULL,
    status varchar(20) NOT NULL,
    extracted_text text,
    structured_result JSON,
    reviewed_result JSON,
    reviewed_at DATETIME(6),
    raw_ai_response JSON,
    provider varchar(100),
    model varchar(200),
    error_code varchar(100),
    error_message varchar(1000),
    captured_profile_version bigint NOT NULL,
    imported_profile_version bigint,
    worker_claim CHAR(36) CHARACTER SET ascii COLLATE ascii_bin,
    lease_expires_at DATETIME(6),
    retry_count integer NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    started_at DATETIME(6),
    completed_at DATETIME(6),
    running_analysis_flag TINYINT
        GENERATED ALWAYS AS (CASE WHEN status IN ('PENDING','PROCESSING') THEN 1 ELSE NULL END) STORED,
    CONSTRAINT fk_cv_analyses_document_owner
        FOREIGN KEY (cv_document_id, candidate_profile_id)
        REFERENCES cv_documents(id, candidate_profile_id) ON DELETE CASCADE,
    UNIQUE (cv_document_id, attempt_number),
    UNIQUE (id, candidate_profile_id),
    UNIQUE KEY uq_cv_analyses_running (cv_document_id, running_analysis_flag),
    CHECK (attempt_number > 0),
    CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED')),
    CHECK (captured_profile_version >= 0),
    CHECK (imported_profile_version IS NULL OR imported_profile_version >= 0),
    CHECK (retry_count >= 0),
    CHECK (structured_result IS NULL OR JSON_TYPE(structured_result) = 'OBJECT'),
    CHECK (reviewed_result IS NULL OR JSON_TYPE(reviewed_result) = 'OBJECT'),
    CHECK ((reviewed_result IS NULL) = (reviewed_at IS NULL)),
    CHECK (provider IS NULL OR TRIM(provider) <> ''),
    CHECK (model IS NULL OR TRIM(model) <> ''),
    CHECK (error_code IS NULL OR TRIM(error_code) <> ''),
    CHECK (error_message IS NULL OR TRIM(error_message) <> ''),
    CHECK (
        (status = 'PENDING'
            AND started_at IS NULL AND completed_at IS NULL
            AND structured_result IS NULL AND error_code IS NULL AND error_message IS NULL
            AND worker_claim IS NULL AND lease_expires_at IS NULL)
        OR
        (status = 'PROCESSING'
            AND started_at IS NOT NULL AND completed_at IS NULL
            AND structured_result IS NULL AND error_code IS NULL AND error_message IS NULL
            AND worker_claim IS NOT NULL AND lease_expires_at IS NOT NULL)
        OR
        (status = 'COMPLETED'
            AND started_at IS NOT NULL AND completed_at IS NOT NULL
            AND structured_result IS NOT NULL AND error_code IS NULL AND error_message IS NULL
            AND worker_claim IS NULL AND lease_expires_at IS NULL)
        OR
        (status = 'FAILED'
            AND completed_at IS NOT NULL AND error_code IS NOT NULL
            AND structured_result IS NULL
            AND worker_claim IS NULL AND lease_expires_at IS NULL)
    )
);

CREATE INDEX idx_cv_analyses_document_created
    ON cv_analyses(cv_document_id, created_at DESC, id ASC);

ALTER TABLE candidate_profiles
    ADD CONSTRAINT fk_candidate_profiles_source_analysis
    FOREIGN KEY (source_analysis_id, id)
    REFERENCES cv_analyses(id, candidate_profile_id)
    ON DELETE RESTRICT;

CREATE TABLE match_results (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE RESTRICT,
    job_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES jobs(id) ON DELETE RESTRICT,
    source_analysis_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    profile_revision bigint NOT NULL,
    job_revision bigint NOT NULL,
    scoring_version varchar(100) NOT NULL,
    total_score DECIMAL(5,2) NOT NULL,
    skill_score DECIMAL(5,2),
    skill_applicable BOOLEAN NOT NULL,
    skill_weight DECIMAL(12,10) NOT NULL,
    experience_score DECIMAL(5,2),
    experience_applicable BOOLEAN NOT NULL,
    experience_weight DECIMAL(12,10) NOT NULL,
    education_score DECIMAL(5,2),
    education_applicable BOOLEAN NOT NULL,
    education_weight DECIMAL(12,10) NOT NULL,
    location_score DECIMAL(5,2),
    location_applicable BOOLEAN NOT NULL,
    location_weight DECIMAL(12,10) NOT NULL,
    language_score DECIMAL(5,2),
    language_applicable BOOLEAN NOT NULL,
    language_weight DECIMAL(12,10) NOT NULL,
    component_evidence JSON NOT NULL,
    explanation text NOT NULL,
    calculated_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_match_results_candidate_job UNIQUE (candidate_profile_id, job_id),
    CONSTRAINT fk_match_result_source
        FOREIGN KEY (source_analysis_id, candidate_profile_id)
        REFERENCES cv_analyses(id, candidate_profile_id) ON DELETE RESTRICT,
    CHECK (profile_revision >= 0 AND job_revision >= 0),
    CHECK (TRIM(scoring_version) <> '' AND TRIM(explanation) <> ''),
    CHECK (total_score BETWEEN 0 AND 100),
    CHECK (JSON_TYPE(component_evidence) = 'OBJECT'),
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
    CHECK (abs(skill_weight + experience_weight + education_weight + location_weight
        + language_weight - 1.0) <= 0.000001)
);

CREATE TABLE match_skill_details (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    match_result_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES match_results(id) ON DELETE CASCADE,
    skill_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES skills(id) ON DELETE RESTRICT,
    skill_name varchar(100) NOT NULL,
    match_type varchar(32) NOT NULL,
    CONSTRAINT uq_match_skill_details_match_skill UNIQUE (match_result_id, skill_id),
    CHECK (TRIM(skill_name) <> ''),
    CHECK (match_type IN ('MATCHED','MISSING_REQUIRED','MISSING_OPTIONAL'))
);

CREATE INDEX idx_match_results_candidate_ranking
    ON match_results(candidate_profile_id, total_score DESC, id ASC);
CREATE INDEX idx_match_results_job_ranking
    ON match_results(job_id, total_score DESC, id ASC);
CREATE INDEX idx_match_results_source ON match_results(source_analysis_id);
CREATE INDEX idx_match_skill_details_skill ON match_skill_details(skill_id);

CREATE TABLE job_applications (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    candidate_profile_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES candidate_profiles(id) ON DELETE RESTRICT,
    job_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES jobs(id) ON DELETE RESTRICT,
    cv_document_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    current_status varchar(32) NOT NULL,
    cover_letter text,
    submitted_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CONSTRAINT fk_job_applications_owned_cv
        FOREIGN KEY (cv_document_id, candidate_profile_id)
        REFERENCES cv_documents(id, candidate_profile_id) ON DELETE RESTRICT,
    CHECK (current_status IN ('SUBMITTED','UNDER_REVIEW','SHORTLISTED','INTERVIEW',
                              'ACCEPTED','REJECTED','WITHDRAWN')),
    CHECK (cover_letter IS NULL OR char_length(cover_letter) <= 5000),
    CHECK (updated_at >= submitted_at),
    CHECK (version >= 0)
);

CREATE INDEX idx_job_applications_candidate_submitted
    ON job_applications(candidate_profile_id, submitted_at DESC, id ASC);
CREATE INDEX idx_job_applications_job_status_submitted
    ON job_applications(job_id, current_status, submitted_at DESC, id ASC);
CREATE INDEX idx_job_applications_job_submitted
    ON job_applications(job_id, submitted_at DESC, id ASC);
CREATE INDEX idx_job_applications_candidate_job_submitted
    ON job_applications(candidate_profile_id, job_id, submitted_at DESC, id ASC);
CREATE INDEX idx_job_applications_cv_owner
    ON job_applications(cv_document_id, candidate_profile_id);

CREATE TABLE application_status_history (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    application_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES job_applications(id) ON DELETE RESTRICT,
    from_status varchar(32),
    to_status varchar(32) NOT NULL,
    changed_by_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    note varchar(1000),
    changed_at DATETIME(6) NOT NULL,
    CHECK (from_status IS NULL OR from_status IN ('SUBMITTED','UNDER_REVIEW','SHORTLISTED',
                                                  'INTERVIEW','ACCEPTED','REJECTED','WITHDRAWN')),
    CHECK (to_status IN ('SUBMITTED','UNDER_REVIEW','SHORTLISTED','INTERVIEW',
                         'ACCEPTED','REJECTED','WITHDRAWN')),
    CHECK ((from_status IS NULL AND to_status = 'SUBMITTED')
        OR (from_status IS NOT NULL AND from_status <> to_status)),
    CHECK (note IS NULL OR char_length(note) <= 1000)
);

CREATE INDEX idx_application_status_history_application_changed
    ON application_status_history(application_id, changed_at ASC, id ASC);

CREATE TABLE recruiter_notes (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    application_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES job_applications(id) ON DELETE RESTRICT,
    author_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    content text NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CHECK (char_length(TRIM(content)) BETWEEN 1 AND 5000),
    CHECK (updated_at >= created_at),
    CHECK (version >= 0)
);

CREATE INDEX idx_recruiter_notes_application_created
    ON recruiter_notes(application_id, created_at DESC, id ASC);

CREATE TABLE interviews (
    id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY,
    application_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES job_applications(id) ON DELETE RESTRICT,
    scheduled_by_user_id CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    scheduled_at DATETIME(6) NOT NULL,
    time_zone varchar(100) NOT NULL,
    mode varchar(20) NOT NULL,
    location_or_url varchar(2048) NOT NULL,
    instructions text,
    candidate_response varchar(20) NOT NULL DEFAULT 'PENDING',
    responded_at DATETIME(6),
    response_request_version bigint,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CHECK (char_length(TRIM(time_zone)) BETWEEN 1 AND 100),
    CHECK (mode IN ('ONSITE','PHONE','VIDEO')),
    CHECK (char_length(TRIM(location_or_url)) BETWEEN 1 AND 2048),
    CHECK (instructions IS NULL OR char_length(instructions) <= 5000),
    CHECK (candidate_response IN ('PENDING','ACCEPTED','DECLINED')),
    CHECK ((candidate_response = 'PENDING' AND responded_at IS NULL AND response_request_version IS NULL)
        OR (candidate_response IN ('ACCEPTED','DECLINED')
            AND responded_at IS NOT NULL AND response_request_version IS NOT NULL)),
    CHECK (response_request_version IS NULL OR response_request_version >= 0),
    CHECK (updated_at >= created_at),
    CHECK (version >= 0)
);

CREATE INDEX idx_interviews_application_scheduled
    ON interviews(application_id, scheduled_at ASC, id ASC);
CREATE INDEX idx_interviews_scheduled
    ON interviews(scheduled_at ASC, id ASC);

-- MySQL accepts but does not enforce column-level REFERENCES clauses, so all
-- single-column relationships are declared explicitly after every table exists.
ALTER TABLE auth_sessions ADD CONSTRAINT fk_auth_sessions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE refresh_tokens ADD CONSTRAINT fk_refresh_tokens_session FOREIGN KEY (session_id) REFERENCES auth_sessions(id) ON DELETE RESTRICT;
ALTER TABLE account_tokens ADD CONSTRAINT fk_account_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE candidate_profiles ADD CONSTRAINT fk_candidate_profiles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE candidate_skills ADD CONSTRAINT fk_candidate_skills_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE, ADD CONSTRAINT fk_candidate_skills_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE RESTRICT;
ALTER TABLE candidate_languages ADD CONSTRAINT fk_candidate_languages_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE, ADD CONSTRAINT fk_candidate_languages_language FOREIGN KEY (language_id) REFERENCES languages(id) ON DELETE RESTRICT;
ALTER TABLE experiences ADD CONSTRAINT fk_experiences_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE;
ALTER TABLE education ADD CONSTRAINT fk_education_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE;
ALTER TABLE certifications ADD CONSTRAINT fk_certifications_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE;
ALTER TABLE candidate_preferred_locations ADD CONSTRAINT fk_candidate_locations_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE;
ALTER TABLE candidate_preferred_titles ADD CONSTRAINT fk_candidate_titles_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE;
ALTER TABLE candidate_preferred_work_modes ADD CONSTRAINT fk_candidate_work_modes_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE;
ALTER TABLE candidate_preferred_contract_types ADD CONSTRAINT fk_candidate_contract_types_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE CASCADE;
ALTER TABLE companies ADD CONSTRAINT fk_companies_verification_user FOREIGN KEY (verification_decided_by) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE company_memberships ADD CONSTRAINT fk_company_memberships_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_company_memberships_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE RESTRICT;
ALTER TABLE company_invitations ADD CONSTRAINT fk_company_invitations_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_company_invitations_inviter FOREIGN KEY (invited_by) REFERENCES users(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_company_invitations_accepter FOREIGN KEY (accepted_by) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE jobs ADD CONSTRAINT fk_jobs_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_jobs_creator FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_jobs_moderator FOREIGN KEY (moderated_by) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE job_skills ADD CONSTRAINT fk_job_skills_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE, ADD CONSTRAINT fk_job_skills_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE RESTRICT;
ALTER TABLE job_languages ADD CONSTRAINT fk_job_languages_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE CASCADE, ADD CONSTRAINT fk_job_languages_language FOREIGN KEY (language_id) REFERENCES languages(id) ON DELETE RESTRICT;
ALTER TABLE cv_documents ADD CONSTRAINT fk_cv_documents_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE RESTRICT;
ALTER TABLE audit_records ADD CONSTRAINT fk_audit_records_actor FOREIGN KEY (actor_user_id) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE match_results ADD CONSTRAINT fk_match_results_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_match_results_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE RESTRICT;
ALTER TABLE match_skill_details ADD CONSTRAINT fk_match_skill_result FOREIGN KEY (match_result_id) REFERENCES match_results(id) ON DELETE CASCADE, ADD CONSTRAINT fk_match_skill_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE RESTRICT;
ALTER TABLE job_applications ADD CONSTRAINT fk_job_applications_profile FOREIGN KEY (candidate_profile_id) REFERENCES candidate_profiles(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_job_applications_job FOREIGN KEY (job_id) REFERENCES jobs(id) ON DELETE RESTRICT;
ALTER TABLE application_status_history ADD CONSTRAINT fk_application_history_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_application_history_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE recruiter_notes ADD CONSTRAINT fk_recruiter_notes_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_recruiter_notes_user FOREIGN KEY (author_user_id) REFERENCES users(id) ON DELETE RESTRICT;
ALTER TABLE interviews ADD CONSTRAINT fk_interviews_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE RESTRICT, ADD CONSTRAINT fk_interviews_user FOREIGN KEY (scheduled_by_user_id) REFERENCES users(id) ON DELETE RESTRICT;

-- Nullable generated keys emulate PostgreSQL partial uniqueness.
ALTER TABLE refresh_tokens ADD COLUMN live_token_flag TINYINT GENERATED ALWAYS AS (CASE WHEN consumed_at IS NULL AND revoked_at IS NULL THEN 1 ELSE NULL END) STORED, ADD UNIQUE INDEX uq_refresh_tokens_live_session (session_id, live_token_flag);
ALTER TABLE company_invitations ADD COLUMN pending_invitation_flag TINYINT GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN 1 ELSE NULL END) STORED, ADD UNIQUE INDEX uq_company_invitations_pending_email (company_id, email, pending_invitation_flag);
ALTER TABLE cv_documents ADD COLUMN primary_cv_flag TINYINT GENERATED ALWAYS AS (CASE WHEN primary_cv THEN 1 ELSE NULL END) STORED, ADD UNIQUE INDEX uq_cv_documents_primary (candidate_profile_id, primary_cv_flag);
ALTER TABLE job_applications ADD COLUMN blocking_application_flag TINYINT GENERATED ALWAYS AS (CASE WHEN current_status IN ('SUBMITTED','UNDER_REVIEW','SHORTLISTED','INTERVIEW','ACCEPTED') THEN 1 ELSE NULL END) STORED, ADD UNIQUE INDEX uq_job_applications_blocking (candidate_profile_id, job_id, blocking_application_flag);

-- Composite replacements for status/Boolean-filtered access paths.
CREATE INDEX idx_candidate_profiles_discovery ON candidate_profiles(profile_visibility, country, city, id);
CREATE INDEX idx_candidate_profiles_source_analysis ON candidate_profiles(source_analysis_id);
CREATE INDEX idx_company_invitations_status_expires ON company_invitations(status, expires_at, id);
CREATE INDEX idx_jobs_public_published ON jobs(status, published_at DESC, id ASC);
CREATE INDEX idx_jobs_public_deadline ON jobs(status, application_deadline, id ASC);
CREATE INDEX idx_cv_documents_deletion_pending ON cv_documents(deletion_pending_at, id);
CREATE INDEX idx_cv_analyses_status_created ON cv_analyses(status, created_at, id);
CREATE INDEX idx_cv_analyses_status_lease ON cv_analyses(status, lease_expires_at, id);
