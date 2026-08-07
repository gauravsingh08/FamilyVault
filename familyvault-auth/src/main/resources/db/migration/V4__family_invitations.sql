CREATE TABLE family_invitations (
    id              UUID PRIMARY KEY,
    family_id       UUID NOT NULL REFERENCES families (id) ON DELETE CASCADE,
    invited_email   VARCHAR(255) NOT NULL,
    invited_by      UUID NOT NULL REFERENCES users (id),
    role_id         BIGINT NOT NULL REFERENCES roles (id),
    token           VARCHAR(64) NOT NULL UNIQUE,
    status          VARCHAR(20) NOT NULL,
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_family_invitations_family ON family_invitations (family_id, status);
CREATE INDEX idx_family_invitations_email ON family_invitations (invited_email);
CREATE INDEX idx_family_invitations_token ON family_invitations (token);

CREATE TABLE auth_audit_logs (
    id              UUID PRIMARY KEY,
    family_id       UUID,
    actor_user_id   UUID,
    action          VARCHAR(50) NOT NULL,
    details         TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_auth_audit_logs_family ON auth_audit_logs (family_id, created_at DESC);
