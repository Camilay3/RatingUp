CREATE TABLE user_achievement_sources (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    achievement_code VARCHAR(50) NOT NULL,
    source_key VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_user_achievement_source UNIQUE (user_id, achievement_code, source_key)
);

CREATE INDEX idx_user_achievement_sources_user_code
    ON user_achievement_sources (user_id, achievement_code);
