CREATE TABLE vault_groups (
    id              UUID PRIMARY KEY,
    family_id       UUID NOT NULL,
    name            VARCHAR(120) NOT NULL,
    description     VARCHAR(500),
    color           VARCHAR(20),
    icon            VARCHAR(40),
    restricted      BOOLEAN NOT NULL DEFAULT FALSE,
    created_by      UUID NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vault_groups_family ON vault_groups (family_id);

CREATE TABLE vault_group_items (
    group_id        UUID NOT NULL REFERENCES vault_groups (id) ON DELETE CASCADE,
    vault_item_id   UUID NOT NULL REFERENCES vault_items (id) ON DELETE CASCADE,
    added_by        UUID NOT NULL,
    added_at        TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (group_id, vault_item_id)
);

CREATE INDEX idx_vault_group_items_item ON vault_group_items (vault_item_id);

CREATE TABLE vault_group_members (
    group_id        UUID NOT NULL REFERENCES vault_groups (id) ON DELETE CASCADE,
    user_id         UUID NOT NULL,
    permission      VARCHAR(20) NOT NULL,
    assigned_by     UUID NOT NULL,
    assigned_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (group_id, user_id)
);

CREATE INDEX idx_vault_group_members_user ON vault_group_members (user_id);
