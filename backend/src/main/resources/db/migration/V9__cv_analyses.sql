CREATE TABLE cv_analyses (
    id uuid PRIMARY KEY,
    cv_document_id uuid NOT NULL,
    candidate_profile_id uuid NOT NULL,
    attempt_number integer NOT NULL,
    status varchar(20) NOT NULL,
    extracted_text text,
    structured_result jsonb,
    reviewed_result jsonb,
    reviewed_at timestamptz,
    raw_ai_response jsonb,
    provider varchar(100),
    model varchar(200),
    error_code varchar(100),
    error_message varchar(1000),
    captured_profile_version bigint NOT NULL,
    imported_profile_version bigint,
    worker_claim uuid,
    lease_expires_at timestamptz,
    retry_count integer NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL,
    started_at timestamptz,
    completed_at timestamptz,
    CONSTRAINT fk_cv_analyses_document_owner
        FOREIGN KEY (cv_document_id, candidate_profile_id)
        REFERENCES cv_documents(id, candidate_profile_id) ON DELETE CASCADE,
    UNIQUE (cv_document_id, attempt_number),
    UNIQUE (id, candidate_profile_id),
    CHECK (attempt_number > 0),
    CHECK (status IN ('PENDING', 'PROCESSING', 'COMPLETED', 'FAILED')),
    CHECK (captured_profile_version >= 0),
    CHECK (imported_profile_version IS NULL OR imported_profile_version >= 0),
    CHECK (retry_count >= 0),
    CHECK (structured_result IS NULL OR jsonb_typeof(structured_result) = 'object'),
    CHECK (reviewed_result IS NULL OR jsonb_typeof(reviewed_result) = 'object'),
    CHECK ((reviewed_result IS NULL) = (reviewed_at IS NULL)),
    CHECK (provider IS NULL OR btrim(provider) <> ''),
    CHECK (model IS NULL OR btrim(model) <> ''),
    CHECK (error_code IS NULL OR btrim(error_code) <> ''),
    CHECK (error_message IS NULL OR btrim(error_message) <> ''),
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

CREATE UNIQUE INDEX uq_cv_analyses_running
    ON cv_analyses(cv_document_id) WHERE status IN ('PENDING', 'PROCESSING');
CREATE INDEX idx_cv_analyses_document_created
    ON cv_analyses(cv_document_id, created_at DESC, id ASC);
CREATE INDEX idx_cv_analyses_pending
    ON cv_analyses(created_at, id) WHERE status = 'PENDING';
CREATE INDEX idx_cv_analyses_processing_lease
    ON cv_analyses(lease_expires_at, id) WHERE status = 'PROCESSING';

ALTER TABLE candidate_profiles
    ADD CONSTRAINT fk_candidate_profiles_source_analysis
    FOREIGN KEY (source_analysis_id, id)
    REFERENCES cv_analyses(id, candidate_profile_id)
    ON DELETE RESTRICT;
