-- Admin audit trail. Records who did what, when, against which target, with a
-- free-form JSON payload. Lives in the auth schema for now; other services can
-- forward events via internal client (future) or REST.

CREATE TABLE auth.audit_event (
    id            UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    tenant_id     UUID         NULL,
    actor_user_id UUID         NULL,
    action        VARCHAR(128) NOT NULL,
    target_type   VARCHAR(64)  NULL,
    target_id     VARCHAR(128) NULL,
    payload       JSONB        NOT NULL DEFAULT '{}'::jsonb,
    ip            VARCHAR(64)  NULL,
    occurred_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX audit_event_tenant_time_idx ON auth.audit_event (tenant_id, occurred_at DESC);
CREATE INDEX audit_event_actor_idx       ON auth.audit_event (actor_user_id);
CREATE INDEX audit_event_action_idx      ON auth.audit_event (action);
