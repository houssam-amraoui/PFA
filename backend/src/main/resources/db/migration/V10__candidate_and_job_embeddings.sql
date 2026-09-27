CREATE TABLE candidate_embeddings (
    id uuid PRIMARY KEY,
    candidate_profile_id uuid NOT NULL UNIQUE REFERENCES candidate_profiles(id) ON DELETE CASCADE,
    source_analysis_id uuid NOT NULL,
    provider varchar(100) NOT NULL,
    model varchar(200) NOT NULL,
    model_revision varchar(100) NOT NULL,
    dimensions integer NOT NULL,
    input_hash bytea NOT NULL,
    embedding vector,
    status varchar(20) NOT NULL,
    source_revision bigint NOT NULL,
    worker_claim uuid,
    lease_expires_at timestamptz,
    retry_count integer NOT NULL DEFAULT 0,
    error_code varchar(100),
    generated_at timestamptz,
    matching_status varchar(20) NOT NULL DEFAULT 'PENDING',
    matching_error_code varchar(100),
    matching_updated_at timestamptz NOT NULL,
    last_scoring_version varchar(100),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT fk_candidate_embedding_source
        FOREIGN KEY (source_analysis_id, candidate_profile_id)
        REFERENCES cv_analyses(id, candidate_profile_id) ON DELETE RESTRICT,
    CHECK (dimensions > 0),
    CHECK (btrim(provider) <> '' AND btrim(model) <> '' AND btrim(model_revision) <> ''),
    CHECK (octet_length(input_hash) = 32),
    CHECK (source_revision >= 0),
    CHECK (retry_count >= 0),
    CHECK (status IN ('PENDING','PROCESSING','READY','FAILED')),
    CHECK (matching_status IN ('PENDING','PROCESSING','READY','FAILED')),
    CHECK (embedding IS NULL OR vector_dims(embedding) = dimensions),
    CHECK (embedding IS NULL OR vector_norm(embedding) > 0),
    CHECK ((status = 'READY') = (embedding IS NOT NULL)),
    CHECK ((status = 'PROCESSING' AND worker_claim IS NOT NULL AND lease_expires_at IS NOT NULL)
        OR (status <> 'PROCESSING' AND worker_claim IS NULL AND lease_expires_at IS NULL)),
    CHECK ((status = 'READY') = (generated_at IS NOT NULL)),
    CHECK ((status = 'FAILED') = (error_code IS NOT NULL))
);

CREATE TABLE job_embeddings (
    id uuid PRIMARY KEY,
    job_id uuid NOT NULL UNIQUE REFERENCES jobs(id) ON DELETE CASCADE,
    provider varchar(100) NOT NULL,
    model varchar(200) NOT NULL,
    model_revision varchar(100) NOT NULL,
    dimensions integer NOT NULL,
    input_hash bytea NOT NULL,
    embedding vector,
    status varchar(20) NOT NULL,
    source_revision bigint NOT NULL,
    worker_claim uuid,
    lease_expires_at timestamptz,
    retry_count integer NOT NULL DEFAULT 0,
    error_code varchar(100),
    generated_at timestamptz,
    matching_status varchar(20) NOT NULL DEFAULT 'PENDING',
    matching_error_code varchar(100),
    matching_updated_at timestamptz NOT NULL,
    last_scoring_version varchar(100),
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CHECK (dimensions > 0),
    CHECK (btrim(provider) <> '' AND btrim(model) <> '' AND btrim(model_revision) <> ''),
    CHECK (octet_length(input_hash) = 32),
    CHECK (source_revision >= 0),
    CHECK (retry_count >= 0),
    CHECK (status IN ('PENDING','PROCESSING','READY','FAILED')),
    CHECK (matching_status IN ('PENDING','PROCESSING','READY','FAILED')),
    CHECK (embedding IS NULL OR vector_dims(embedding) = dimensions),
    CHECK (embedding IS NULL OR vector_norm(embedding) > 0),
    CHECK ((status = 'READY') = (embedding IS NOT NULL)),
    CHECK ((status = 'PROCESSING' AND worker_claim IS NOT NULL AND lease_expires_at IS NOT NULL)
        OR (status <> 'PROCESSING' AND worker_claim IS NULL AND lease_expires_at IS NULL)),
    CHECK ((status = 'READY') = (generated_at IS NOT NULL)),
    CHECK ((status = 'FAILED') = (error_code IS NOT NULL))
);

CREATE INDEX idx_candidate_embeddings_pending ON candidate_embeddings(created_at, id) WHERE status = 'PENDING';
CREATE INDEX idx_candidate_embeddings_lease ON candidate_embeddings(lease_expires_at, id) WHERE status = 'PROCESSING';
CREATE INDEX idx_candidate_embeddings_source ON candidate_embeddings(source_analysis_id);
CREATE INDEX idx_job_embeddings_pending ON job_embeddings(created_at, id) WHERE status = 'PENDING';
CREATE INDEX idx_job_embeddings_lease ON job_embeddings(lease_expires_at, id) WHERE status = 'PROCESSING';
