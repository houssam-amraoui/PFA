CREATE TABLE candidate_profiles (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
    city varchar(100),
    country char(2),
    phone varchar(30),
    headline varchar(200),
    summary text,
    total_experience_years numeric(4,2),
    education_level varchar(32),
    profile_visibility varchar(20) NOT NULL DEFAULT 'PRIVATE',
    source_analysis_id uuid,
    profile_revision bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    version bigint NOT NULL DEFAULT 0,
    CHECK (city IS NULL OR country IS NOT NULL),
    CHECK (country IS NULL OR country ~ '^[A-Z]{2}$'),
    CHECK (phone IS NULL OR char_length(phone) <= 30),
    CHECK (summary IS NULL OR char_length(summary) <= 5000),
    CHECK (total_experience_years IS NULL OR total_experience_years BETWEEN 0 AND 80),
    CHECK (education_level IS NULL OR education_level IN ('NONE','SECONDARY','ASSOCIATE','BACHELOR','MASTER','DOCTORATE')),
    CHECK (profile_visibility IN ('PRIVATE','DISCOVERABLE')),
    CHECK (profile_revision >= 0),
    CHECK (version >= 0)
);

CREATE INDEX idx_candidate_profiles_discovery ON candidate_profiles (country, city, id)
    WHERE profile_visibility = 'DISCOVERABLE';
CREATE INDEX idx_candidate_profiles_source_analysis ON candidate_profiles (source_analysis_id)
    WHERE source_analysis_id IS NOT NULL;

CREATE TABLE skills (
    id uuid PRIMARY KEY,
    normalized_name varchar(100) NOT NULL UNIQUE,
    display_name varchar(100) NOT NULL,
    CHECK (normalized_name = lower(btrim(normalized_name)) AND normalized_name <> ''),
    CHECK (btrim(display_name) <> '')
);

CREATE TABLE languages (
    id uuid PRIMARY KEY,
    normalized_name varchar(100) NOT NULL UNIQUE,
    display_name varchar(100) NOT NULL,
    CHECK (normalized_name = lower(btrim(normalized_name)) AND normalized_name <> ''),
    CHECK (btrim(display_name) <> '')
);

CREATE TABLE candidate_skills (
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    skill_id uuid NOT NULL REFERENCES skills(id) ON DELETE RESTRICT,
    proficiency_level varchar(32),
    years_of_experience numeric(4,2),
    source varchar(20) NOT NULL,
    PRIMARY KEY (candidate_profile_id, skill_id),
    CHECK (proficiency_level IS NULL OR proficiency_level IN ('BEGINNER','INTERMEDIATE','ADVANCED','EXPERT')),
    CHECK (years_of_experience IS NULL OR years_of_experience BETWEEN 0 AND 80),
    CHECK (source IN ('MANUAL','AI_REVIEWED','AI'))
);
CREATE INDEX idx_candidate_skills_reverse ON candidate_skills (skill_id, candidate_profile_id);

CREATE TABLE candidate_languages (
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    language_id uuid NOT NULL REFERENCES languages(id) ON DELETE RESTRICT,
    level varchar(32) NOT NULL,
    PRIMARY KEY (candidate_profile_id, language_id),
    CHECK (level IN ('BEGINNER','INTERMEDIATE','ADVANCED','FLUENT','NATIVE'))
);
CREATE INDEX idx_candidate_languages_reverse ON candidate_languages (language_id, candidate_profile_id);

CREATE TABLE experiences (
    id uuid PRIMARY KEY,
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    job_title varchar(200) NOT NULL CHECK (btrim(job_title) <> ''),
    company_name varchar(200) NOT NULL CHECK (btrim(company_name) <> ''),
    start_date date NOT NULL,
    end_date date,
    current boolean NOT NULL,
    description text,
    position integer NOT NULL,
    CHECK (date_trunc('month', start_date)::date = start_date),
    CHECK (end_date IS NULL OR date_trunc('month', end_date)::date = end_date),
    CHECK (end_date IS NULL OR end_date >= start_date),
    CHECK (current = (end_date IS NULL)),
    CHECK (description IS NULL OR char_length(description) <= 10000),
    CHECK (position >= 0)
);
CREATE INDEX idx_experiences_profile_position ON experiences (candidate_profile_id, position, id);

CREATE TABLE education (
    id uuid PRIMARY KEY,
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    degree varchar(200) NOT NULL CHECK (btrim(degree) <> ''),
    field_of_study varchar(200),
    institution varchar(200) NOT NULL CHECK (btrim(institution) <> ''),
    level varchar(32),
    start_date date,
    end_date date,
    position integer NOT NULL,
    CHECK (level IS NULL OR level IN ('NONE','SECONDARY','ASSOCIATE','BACHELOR','MASTER','DOCTORATE')),
    CHECK (start_date IS NULL OR date_trunc('month', start_date)::date = start_date),
    CHECK (end_date IS NULL OR date_trunc('month', end_date)::date = end_date),
    CHECK (start_date IS NULL OR end_date IS NULL OR end_date >= start_date),
    CHECK (position >= 0)
);
CREATE INDEX idx_education_profile_position ON education (candidate_profile_id, position, id);

CREATE TABLE certifications (
    id uuid PRIMARY KEY,
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    name varchar(200) NOT NULL CHECK (btrim(name) <> ''),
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
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    normalized_title varchar(200) NOT NULL,
    display_title varchar(200) NOT NULL CHECK (btrim(display_title) <> ''),
    PRIMARY KEY (candidate_profile_id, normalized_title),
    CHECK (normalized_title = lower(btrim(normalized_title)) AND normalized_title <> '')
);

CREATE TABLE candidate_preferred_locations (
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    country char(2) NOT NULL CHECK (country ~ '^[A-Z]{2}$'),
    city_key varchar(100) NOT NULL,
    city varchar(100),
    PRIMARY KEY (candidate_profile_id, country, city_key),
    CHECK (city_key = lower(btrim(city_key))),
    CHECK ((city IS NULL AND city_key = '') OR (city IS NOT NULL AND city_key <> ''))
);

CREATE TABLE candidate_preferred_work_modes (
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    work_mode varchar(20) NOT NULL CHECK (work_mode IN ('ONSITE','REMOTE','HYBRID')),
    PRIMARY KEY (candidate_profile_id, work_mode)
);

CREATE TABLE candidate_preferred_contract_types (
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    contract_type varchar(32) NOT NULL CHECK (contract_type IN ('FULL_TIME','PART_TIME','CONTRACT','INTERNSHIP','TEMPORARY')),
    PRIMARY KEY (candidate_profile_id, contract_type)
);
