CREATE TABLE interviews (
    id uuid PRIMARY KEY,
    application_id uuid NOT NULL REFERENCES job_applications(id) ON DELETE RESTRICT,
    scheduled_by_user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    scheduled_at timestamptz NOT NULL,
    time_zone varchar(100) NOT NULL,
    mode varchar(20) NOT NULL,
    location_or_url varchar(2048) NOT NULL,
    instructions text,
    candidate_response varchar(20) NOT NULL DEFAULT 'PENDING',
    responded_at timestamptz,
    response_request_version bigint,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CHECK (char_length(btrim(time_zone)) BETWEEN 1 AND 100),
    CHECK (mode IN ('ONSITE','PHONE','VIDEO')),
    CHECK (char_length(btrim(location_or_url)) BETWEEN 1 AND 2048),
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
