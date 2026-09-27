CREATE TABLE recruiter_notes (
    id uuid PRIMARY KEY,
    application_id uuid NOT NULL REFERENCES job_applications(id) ON DELETE RESTRICT,
    author_user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    content text NOT NULL,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CHECK (char_length(btrim(content)) BETWEEN 1 AND 5000),
    CHECK (updated_at >= created_at),
    CHECK (version >= 0)
);

CREATE INDEX idx_recruiter_notes_application_created
    ON recruiter_notes(application_id, created_at DESC, id ASC);
