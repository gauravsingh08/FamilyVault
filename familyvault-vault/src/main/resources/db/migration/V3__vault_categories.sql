CREATE TABLE vault_categories (
    id          UUID PRIMARY KEY,
    family_id   UUID,
    code        VARCHAR(50) NOT NULL,
    label       VARCHAR(80) NOT NULL,
    icon        VARCHAR(40),
    system      BOOLEAN NOT NULL DEFAULT FALSE,
    created_by  UUID,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_vault_cat_system ON vault_categories (code) WHERE family_id IS NULL;
CREATE UNIQUE INDEX uq_vault_cat_family ON vault_categories (family_id, code) WHERE family_id IS NOT NULL;
CREATE INDEX idx_vault_categories_family ON vault_categories (family_id);

INSERT INTO vault_categories (id, family_id, code, label, icon, system, created_by, created_at) VALUES
    (gen_random_uuid(), NULL, 'NETFLIX', 'Netflix', 'streaming', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'PRIME_VIDEO', 'Prime Video', 'streaming', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'DISNEY_HOTSTAR', 'Disney+ Hotstar', 'streaming', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'YOUTUBE', 'YouTube', 'streaming', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'SPOTIFY', 'Spotify', 'music', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'WIFI', 'WiFi', 'network', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'ROUTER_ADMIN', 'Router Admin', 'network', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'BANKING', 'Banking', 'finance', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'CREDIT_CARD', 'Credit Card', 'finance', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'UPI_WALLET', 'UPI / Wallet', 'finance', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'EMAIL', 'Email', 'communication', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'SOCIAL_MEDIA', 'Social Media', 'social', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'SHOPPING', 'Shopping', 'shopping', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'GAMING', 'Gaming', 'gaming', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'SOFTWARE_LICENSE', 'Software License', 'software', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'CLOUD_STORAGE', 'Cloud Storage', 'cloud', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'WORK', 'Work', 'work', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'EDUCATION', 'Education', 'education', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'INSURANCE', 'Insurance', 'finance', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'GOVERNMENT_ID', 'Government ID', 'identity', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'UTILITY_BILL', 'Utility Bill', 'utilities', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'TRAVEL', 'Travel', 'travel', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'HEALTH', 'Health', 'health', TRUE, NULL, NOW()),
    (gen_random_uuid(), NULL, 'CUSTOM', 'Other', 'other', TRUE, NULL, NOW());
