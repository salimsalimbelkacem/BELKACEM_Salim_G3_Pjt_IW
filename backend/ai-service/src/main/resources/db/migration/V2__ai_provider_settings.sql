CREATE TABLE IF NOT EXISTS ai.ai_provider_settings (
    id INTEGER PRIMARY KEY,
    mode VARCHAR(16) NOT NULL,
    base_url VARCHAR(512),
    model VARCHAR(128),
    api_key_encrypted TEXT,
    updated_by UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
