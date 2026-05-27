-- Align role and user_role_scope with BaseEntity (optimistic locking + last-modified audit).
ALTER TABLE auth.role
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN version    BIGINT      NOT NULL DEFAULT 0;

ALTER TABLE auth.user_role_scope
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN version    BIGINT      NOT NULL DEFAULT 0;
