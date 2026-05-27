-- Auth lifecycle: password reset, email verification, invitations, MFA scaffold.
-- Tokens are stored as SHA-256 hex hashes; only the bearer ever sees the raw value.

ALTER TABLE auth.app_user
    ADD COLUMN email_verified_at TIMESTAMPTZ NULL,
    ADD COLUMN mfa_enabled       BOOLEAN     NOT NULL DEFAULT FALSE;

CREATE TABLE auth.password_reset_token (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     UUID         NOT NULL REFERENCES auth.app_user(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64)  NOT NULL UNIQUE,
    issued_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ  NOT NULL,
    consumed_at TIMESTAMPTZ  NULL
);
CREATE INDEX password_reset_token_user_idx ON auth.password_reset_token (user_id);

CREATE TABLE auth.email_verification_token (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     UUID         NOT NULL REFERENCES auth.app_user(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64)  NOT NULL UNIQUE,
    issued_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ  NOT NULL,
    consumed_at TIMESTAMPTZ  NULL
);
CREATE INDEX email_verification_token_user_idx ON auth.email_verification_token (user_id);

CREATE TABLE auth.invitation (
    id              UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id       UUID         NOT NULL,
    email           VARCHAR(320) NOT NULL,
    display_name    VARCHAR(255) NOT NULL,
    role_id         UUID         NOT NULL REFERENCES auth.role(id) ON DELETE RESTRICT,
    scope_root      LTREE        NOT NULL,
    token_hash      VARCHAR(64)  NOT NULL UNIQUE,
    invited_by      UUID         NULL REFERENCES auth.app_user(id) ON DELETE SET NULL,
    issued_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at      TIMESTAMPTZ  NOT NULL,
    accepted_at     TIMESTAMPTZ  NULL,
    revoked_at      TIMESTAMPTZ  NULL,
    accepted_user_id UUID        NULL REFERENCES auth.app_user(id) ON DELETE SET NULL
);
CREATE INDEX invitation_tenant_idx ON auth.invitation (tenant_id);
CREATE INDEX invitation_email_idx  ON auth.invitation (lower(email));
