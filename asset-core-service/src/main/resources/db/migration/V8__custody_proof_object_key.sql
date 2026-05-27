-- Sprint 8: proof-of-handover photo for custody transfers (ADR-018).
-- Existing rows are backfilled with an empty-string sentinel so the column can
-- be NOT NULL; sentinel is dropped after backfill.

ALTER TABLE asset_core.custody_transfer
    ADD COLUMN proof_object_key VARCHAR(512);

UPDATE asset_core.custody_transfer SET proof_object_key = '' WHERE proof_object_key IS NULL;

ALTER TABLE asset_core.custody_transfer
    ALTER COLUMN proof_object_key SET NOT NULL;
