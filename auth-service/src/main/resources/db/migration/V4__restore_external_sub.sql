-- Sprint 1 dev-mode token exchange: reintroduce Keycloak external subject so
-- /token can mint EquiTrack JWTs from a verified KC sub. Password auth from
-- V3 stays usable in parallel — password_hash becomes nullable so users
-- created via the KC exchange flow don't need a password.

ALTER TABLE auth.app_user
    ADD COLUMN external_sub VARCHAR(255) NULL;

ALTER TABLE auth.app_user
    ADD CONSTRAINT app_user_external_sub_key UNIQUE (external_sub);

ALTER TABLE auth.app_user
    ALTER COLUMN password_hash DROP NOT NULL;
