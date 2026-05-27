-- Align org_tier with BaseEntity (adds optimistic locking + last-modified audit).
ALTER TABLE organization.org_tier
    ADD COLUMN updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    ADD COLUMN version    BIGINT      NOT NULL DEFAULT 0;
