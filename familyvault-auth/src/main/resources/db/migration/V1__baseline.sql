-- Phase 1 baseline. Domain tables arrive in Phase 2.
CREATE TABLE IF NOT EXISTS auth_schema_meta (
    id          BIGSERIAL PRIMARY KEY,
    service     VARCHAR(64) NOT NULL DEFAULT 'familyvault-auth',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO auth_schema_meta (service) VALUES ('familyvault-auth');
