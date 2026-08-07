ALTER TABLE vault_items
    ADD COLUMN deleted BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN deleted_at TIMESTAMPTZ,
    ADD COLUMN deleted_by UUID,
    ADD COLUMN expires_at TIMESTAMPTZ,
    ADD COLUMN remind_before_days INTEGER;

CREATE INDEX idx_vault_items_deleted ON vault_items (family_id, deleted);
CREATE INDEX idx_vault_items_expires ON vault_items (family_id, expires_at)
    WHERE deleted = FALSE AND expires_at IS NOT NULL;

CREATE TABLE vault_favorites (
    id              UUID PRIMARY KEY,
    vault_item_id   UUID NOT NULL REFERENCES vault_items (id) ON DELETE CASCADE,
    user_id         UUID NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_vault_favorite UNIQUE (vault_item_id, user_id)
);

CREATE INDEX idx_vault_favorites_user ON vault_favorites (user_id, vault_item_id);

CREATE TABLE password_history (
    id                  UUID PRIMARY KEY,
    vault_item_id       UUID NOT NULL REFERENCES vault_items (id) ON DELETE CASCADE,
    encrypted_password  TEXT NOT NULL,
    changed_by          UUID NOT NULL,
    changed_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_password_history_item ON password_history (vault_item_id, changed_at DESC);

CREATE TABLE vault_qr_tokens (
    id              UUID PRIMARY KEY,
    vault_item_id   UUID NOT NULL REFERENCES vault_items (id) ON DELETE CASCADE,
    family_id       UUID NOT NULL,
    token           VARCHAR(64) NOT NULL UNIQUE,
    qr_type         VARCHAR(20) NOT NULL,
    created_by      UUID NOT NULL,
    expires_at      TIMESTAMPTZ NOT NULL,
    max_uses        INTEGER,
    use_count       INTEGER NOT NULL DEFAULT 0,
    revoked         BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vault_qr_tokens_item ON vault_qr_tokens (vault_item_id, created_at DESC);
CREATE INDEX idx_vault_qr_tokens_token ON vault_qr_tokens (token);
