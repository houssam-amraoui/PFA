CREATE TABLE cv_documents (
    id uuid PRIMARY KEY,
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE RESTRICT,
    original_filename varchar(255) NOT NULL,
    stored_filename varchar(255) NOT NULL UNIQUE,
    storage_key varchar(1024) NOT NULL UNIQUE,
    mime_type varchar(100) NOT NULL,
    size_bytes bigint NOT NULL,
    primary_cv boolean NOT NULL DEFAULT false,
    uploaded_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    deletion_pending_at timestamptz,
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (id, candidate_profile_id),
    CHECK (btrim(original_filename) <> ''),
    CHECK (btrim(stored_filename) <> ''),
    CHECK (btrim(storage_key) <> ''),
    CHECK (mime_type IN ('application/pdf',
        'application/vnd.openxmlformats-officedocument.wordprocessingml.document')),
    CHECK (size_bytes > 0),
    CHECK (deletion_pending_at IS NULL OR primary_cv = false),
    CHECK (version >= 0)
);

CREATE UNIQUE INDEX uq_cv_documents_primary
    ON cv_documents(candidate_profile_id) WHERE primary_cv = true;
CREATE INDEX idx_cv_documents_profile_uploaded
    ON cv_documents(candidate_profile_id, uploaded_at DESC, id ASC);
CREATE INDEX idx_cv_documents_deletion_pending
    ON cv_documents(deletion_pending_at, id) WHERE deletion_pending_at IS NOT NULL;

CREATE TABLE audit_records (
    id uuid PRIMARY KEY,
    actor_user_id uuid REFERENCES users(id) ON DELETE RESTRICT,
    action varchar(100) NOT NULL,
    target_type varchar(50) NOT NULL,
    target_id uuid NOT NULL,
    occurred_at timestamptz NOT NULL,
    correlation_id uuid NOT NULL,
    metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
    CHECK (btrim(action) <> ''),
    CHECK (btrim(target_type) <> ''),
    CHECK (jsonb_typeof(metadata) = 'object')
);

CREATE INDEX idx_audit_records_target
    ON audit_records(target_type, target_id, occurred_at DESC, id ASC);
CREATE INDEX idx_audit_records_actor
    ON audit_records(actor_user_id, occurred_at DESC, id ASC);
