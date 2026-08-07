-- Phase 1 baseline. Domain tables arrive in Phase 3.
CREATE TABLE IF NOT EXISTS vault_schema_meta (
    id          BIGSERIAL PRIMARY KEY,
    service     VARCHAR(64) NOT NULL DEFAULT 'familyvault-vault',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO vault_schema_meta (service) VALUES ('familyvault-vault');
