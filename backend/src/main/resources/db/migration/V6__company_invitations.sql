CREATE TABLE company_invitations (
    id uuid PRIMARY KEY,
    company_id uuid NOT NULL REFERENCES companies(id) ON DELETE RESTRICT,
    email varchar(254) NOT NULL CHECK (email = lower(btrim(email))),
    token_hash bytea NOT NULL UNIQUE CHECK (octet_length(token_hash) = 32),
    invited_by uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    status varchar(20) NOT NULL DEFAULT 'PENDING',
    expires_at timestamptz NOT NULL,
    accepted_at timestamptz,
    accepted_by uuid REFERENCES users(id) ON DELETE RESTRICT,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    CHECK (status IN ('PENDING','ACCEPTED','EXPIRED','REVOKED')),
    CHECK (expires_at > created_at),
    CHECK ((status = 'ACCEPTED') = (accepted_at IS NOT NULL AND accepted_by IS NOT NULL)),
    CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL))
);

CREATE UNIQUE INDEX uq_company_invitations_pending_email
    ON company_invitations (company_id, email) WHERE status = 'PENDING';
CREATE INDEX idx_company_invitations_company_created
    ON company_invitations (company_id, created_at DESC, id ASC);
CREATE INDEX idx_company_invitations_pending_expires
    ON company_invitations (expires_at) WHERE status = 'PENDING';
