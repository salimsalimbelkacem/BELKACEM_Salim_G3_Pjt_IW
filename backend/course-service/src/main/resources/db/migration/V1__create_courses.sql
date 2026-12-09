CREATE TABLE courses (
    id UUID PRIMARY KEY,
    owner_id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_key VARCHAR(255) NOT NULL,
    extracted_text TEXT NOT NULL,
    page_count INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_courses_storage_key UNIQUE (storage_key),
    CONSTRAINT ck_courses_file_size CHECK (file_size > 0),
    CONSTRAINT ck_courses_page_count CHECK (page_count > 0)
);

CREATE INDEX idx_courses_owner_id ON courses (owner_id);
CREATE INDEX idx_courses_created_at ON courses (created_at DESC);
CREATE INDEX idx_courses_title_lower ON courses (LOWER(title));
