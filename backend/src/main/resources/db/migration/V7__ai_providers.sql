-- V7: AI provider configurations table
CREATE TABLE ai_providers (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(64) NOT NULL,
    provider_type VARCHAR(32) NOT NULL,
    base_url VARCHAR(256) NOT NULL,
    api_key VARCHAR(512) NOT NULL DEFAULT '',
    chat_model VARCHAR(128) NOT NULL,
    embedding_model VARCHAR(128),
    embedding_dimensions INT DEFAULT 1536,
    temperature DOUBLE PRECISION DEFAULT 0.4,
    timeout_seconds INT DEFAULT 60,
    is_active BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

-- Insert default mock provider
INSERT INTO ai_providers (name, provider_type, base_url, api_key, chat_model, is_active)
VALUES ('Mock (默认)', 'mock', 'http://localhost', '', 'mock', TRUE);
