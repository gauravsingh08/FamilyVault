CREATE TABLE user_profile_images (
    user_id             UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    object_key          VARCHAR(512) NOT NULL,
    original_file_name  VARCHAR(255) NOT NULL,
    content_type        VARCHAR(100) NOT NULL,
    file_size           BIGINT NOT NULL,
    uploaded_at         TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_user_profile_images_object_key ON user_profile_images(object_key);
