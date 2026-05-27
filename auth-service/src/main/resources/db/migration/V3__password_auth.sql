-- Replace Keycloak external-sub identity with native email/password authentication.
-- Drops external_sub, adds BCrypt password hash and lockout fields, introduces
-- refresh_token table for rotating refresh tokens. Seeds a bootstrap SYS_ADMIN
-- (admin@equitrack.local / admin123) so the dev environment is usable immediately.

ALTER TABLE auth.app_user DROP CONSTRAINT IF EXISTS app_user_external_sub_key;
ALTER TABLE auth.app_user DROP COLUMN IF EXISTS external_sub;

ALTER TABLE auth.app_user
    ADD COLUMN password_hash       VARCHAR(100) NOT NULL DEFAULT '!',
    ADD COLUMN failed_login_count  INT          NOT NULL DEFAULT 0,
    ADD COLUMN locked_until        TIMESTAMPTZ  NULL;

-- Strip the placeholder default; new rows must supply a real hash.
ALTER TABLE auth.app_user ALTER COLUMN password_hash DROP DEFAULT;

CREATE TABLE auth.refresh_token (
    id          UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    user_id     UUID NOT NULL REFERENCES auth.app_user(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64)  NOT NULL UNIQUE,            -- SHA-256 hex of the opaque token
    issued_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ  NOT NULL,
    revoked_at  TIMESTAMPTZ  NULL
);

CREATE INDEX refresh_token_user_active_idx
    ON auth.refresh_token (user_id) WHERE revoked_at IS NULL;

-- Bootstrap tenant + admin. Fixed UUIDs so dev tooling can reference them.
-- BCrypt hash below is for the literal password "admin123" (strength 10).
INSERT INTO auth.app_user (id, tenant_id, email, display_name, status, password_hash)
VALUES (
    '00000000-0000-0000-0000-0000000000a1',
    '00000000-0000-0000-0000-000000000001',
    'admin@equitrack.local',
    'System Administrator',
    'ACTIVE',
    '$2y$10$JzXikSEm3SrmZakrvv/6M.F7/sT0xxaVkheKR0UO4g1XSIpQBR/Ke'
);

INSERT INTO auth.role (id, tenant_id, code, label, permissions)
VALUES (
    '00000000-0000-0000-0000-0000000000a2',
    '00000000-0000-0000-0000-000000000001',
    'SYS_ADMIN',
    'System Administrator',
    '["*"]'::jsonb
);

INSERT INTO auth.user_role_scope (id, tenant_id, user_id, role_id, scope_root)
VALUES (
    '00000000-0000-0000-0000-0000000000a3',
    '00000000-0000-0000-0000-000000000001',
    '00000000-0000-0000-0000-0000000000a1',
    '00000000-0000-0000-0000-0000000000a2',
    'root'
);
