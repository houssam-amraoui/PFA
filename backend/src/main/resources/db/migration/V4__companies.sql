CREATE TABLE companies (
    id uuid PRIMARY KEY,
    name varchar(200) NOT NULL CHECK (btrim(name) <> ''),
    description text,
    industry varchar(200),
    website varchar(2048),
    city varchar(100),
    country char(2),
    logo_path varchar(1024),
    verification_status varchar(20) NOT NULL DEFAULT 'PENDING',
    verification_reason varchar(1000),
    verification_decided_by uuid REFERENCES users(id) ON DELETE RESTRICT,
    verification_decided_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT transaction_timestamp(),
    version bigint NOT NULL DEFAULT 0,
    CHECK (description IS NULL OR char_length(description) <= 10000),
    CHECK (industry IS NULL OR btrim(industry) <> ''),
    CHECK (website IS NULL OR btrim(website) <> ''),
    CHECK (city IS NULL OR btrim(city) <> ''),
    CHECK (city IS NULL OR country IS NOT NULL),
    CHECK (country IS NULL OR country ~ '^[A-Z]{2}$'),
    CHECK (verification_status IN ('PENDING','VERIFIED','REJECTED')),
    CHECK (verification_reason IS NULL OR btrim(verification_reason) <> ''),
    CHECK (verification_status <> 'REJECTED' OR verification_reason IS NOT NULL),
    CHECK (version >= 0)
);

CREATE INDEX idx_companies_verification_created
    ON companies (verification_status, created_at DESC, id ASC);
