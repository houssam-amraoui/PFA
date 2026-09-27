CREATE TABLE company_memberships (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL UNIQUE REFERENCES users(id) ON DELETE RESTRICT,
    company_id uuid NOT NULL REFERENCES companies(id) ON DELETE RESTRICT,
    membership_role varchar(32) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    version bigint NOT NULL DEFAULT 0,
    CHECK (membership_role IN ('RECRUITER','COMPANY_ADMIN')),
    CHECK (version >= 0)
);

CREATE INDEX idx_company_memberships_company_active_created
    ON company_memberships (company_id, active, created_at DESC, id ASC);
