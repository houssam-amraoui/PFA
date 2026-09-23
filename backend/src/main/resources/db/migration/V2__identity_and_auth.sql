CREATE TABLE users (
    id uuid PRIMARY KEY,
    first_name varchar(100) NOT NULL CHECK (btrim(first_name) <> ''),
    last_name varchar(100) NOT NULL CHECK (btrim(last_name) <> ''),
    email varchar(254) NOT NULL UNIQUE CHECK (email = lower(btrim(email))),
    password_hash varchar(255) NOT NULL,
    role varchar(32) NOT NULL CHECK (role IN ('CANDIDATE','RECRUITER','COMPANY_ADMIN','PLATFORM_ADMIN')),
    enabled boolean NOT NULL DEFAULT true,
    email_verified_at timestamptz,
    security_version bigint NOT NULL DEFAULT 0 CHECK (security_version >= 0),
    terms_version varchar(100) NOT NULL,
    terms_accepted_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0)
);

CREATE INDEX idx_users_created ON users (created_at DESC, id ASC);
CREATE INDEX idx_users_role_enabled_created ON users (role, enabled, created_at DESC, id ASC);

CREATE TABLE auth_sessions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    revocation_reason varchar(100),
    CHECK (expires_at > created_at)
);

CREATE INDEX idx_auth_sessions_user_created ON auth_sessions (user_id, created_at DESC);
CREATE INDEX idx_auth_sessions_expires ON auth_sessions (expires_at);

CREATE TABLE refresh_tokens (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES auth_sessions(id) ON DELETE RESTRICT,
    token_hash bytea NOT NULL UNIQUE CHECK (octet_length(token_hash) = 32),
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    consumed_at timestamptz,
    revoked_at timestamptz,
    CHECK (expires_at > created_at)
);

CREATE UNIQUE INDEX uq_refresh_tokens_live_session ON refresh_tokens (session_id)
    WHERE consumed_at IS NULL AND revoked_at IS NULL;
CREATE INDEX idx_refresh_tokens_session_created ON refresh_tokens (session_id, created_at DESC);
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens (expires_at);

CREATE TABLE account_tokens (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    purpose varchar(32) NOT NULL CHECK (purpose IN ('PASSWORD_RESET','EMAIL_VERIFICATION')),
    token_hash bytea NOT NULL UNIQUE CHECK (octet_length(token_hash) = 32),
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    consumed_at timestamptz,
    revoked_at timestamptz,
    CHECK (expires_at > created_at)
);

CREATE INDEX idx_account_tokens_user_purpose_created ON account_tokens (user_id, purpose, created_at DESC);
CREATE INDEX idx_account_tokens_expires ON account_tokens (expires_at);
