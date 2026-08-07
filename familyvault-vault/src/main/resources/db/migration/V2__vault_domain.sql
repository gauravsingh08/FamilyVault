CREATE TABLE vault_items (
    id                  UUID PRIMARY KEY,
    family_id           UUID NOT NULL,
    created_by          UUID NOT NULL,
    title               VARCHAR(200) NOT NULL,
    category            VARCHAR(50) NOT NULL,
    username            VARCHAR(255),
    secret_encrypted    TEXT NOT NULL,
    notes               TEXT,
    url                 VARCHAR(500),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vault_items_family_id ON vault_items (family_id);
CREATE INDEX idx_vault_items_category ON vault_items (family_id, category);
CREATE INDEX idx_vault_items_title ON vault_items (family_id, title);

CREATE TABLE vault_shares (
    id                      UUID PRIMARY KEY,
    vault_item_id           UUID NOT NULL REFERENCES vault_items (id) ON DELETE CASCADE,
    shared_with_user_id     UUID NOT NULL,
    permission              VARCHAR(20) NOT NULL,
    shared_by               UUID NOT NULL,
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_vault_share UNIQUE (vault_item_id, shared_with_user_id)
);

CREATE INDEX idx_vault_shares_user ON vault_shares (shared_with_user_id);

CREATE TABLE audit_logs (
    id              UUID PRIMARY KEY,
    family_id       UUID NOT NULL,
    vault_item_id   UUID,
    actor_user_id   UUID NOT NULL,
    action          VARCHAR(50) NOT NULL,
    details         TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_family ON audit_logs (family_id, created_at DESC);
