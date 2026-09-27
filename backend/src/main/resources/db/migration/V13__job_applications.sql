CREATE TABLE job_applications (
    id uuid PRIMARY KEY,
    candidate_profile_id uuid NOT NULL REFERENCES candidate_profiles(id) ON DELETE RESTRICT,
    job_id uuid NOT NULL REFERENCES jobs(id) ON DELETE RESTRICT,
    cv_document_id uuid NOT NULL,
    current_status varchar(32) NOT NULL,
    cover_letter text,
    submitted_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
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

CREATE UNIQUE INDEX uq_job_applications_blocking
    ON job_applications(candidate_profile_id, job_id)
    WHERE current_status IN ('SUBMITTED','UNDER_REVIEW','SHORTLISTED','INTERVIEW','ACCEPTED');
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
    id uuid PRIMARY KEY,
    application_id uuid NOT NULL REFERENCES job_applications(id) ON DELETE RESTRICT,
    from_status varchar(32),
    to_status varchar(32) NOT NULL,
    changed_by_user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    note varchar(1000),
    changed_at timestamptz NOT NULL,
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
