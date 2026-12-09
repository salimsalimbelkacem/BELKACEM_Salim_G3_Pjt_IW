CREATE TABLE quizzes (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL,
    owner_id UUID NOT NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    difficulty VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    question_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_quizzes_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT ck_quizzes_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT ck_quizzes_question_count CHECK (question_count >= 0),
    CONSTRAINT ck_quizzes_published_at CHECK (
        (status = 'PUBLISHED' AND published_at IS NOT NULL)
        OR (status = 'DRAFT' AND published_at IS NULL)
    )
);

CREATE INDEX idx_quizzes_status_created ON quizzes (status, created_at DESC);
CREATE INDEX idx_quizzes_owner_created ON quizzes (owner_id, created_at DESC);
CREATE INDEX idx_quizzes_course_id ON quizzes (course_id);
CREATE INDEX idx_quizzes_title_lower ON quizzes (LOWER(title));

CREATE TABLE questions (
    id UUID PRIMARY KEY,
    quiz_id UUID NOT NULL REFERENCES quizzes (id) ON DELETE CASCADE,
    prompt TEXT NOT NULL,
    explanation TEXT,
    position INTEGER NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_questions_quiz_position UNIQUE (quiz_id, position),
    CONSTRAINT ck_questions_position CHECK (position >= 0)
);

CREATE INDEX idx_questions_quiz_id ON questions (quiz_id, position);

CREATE TABLE answers (
    id UUID PRIMARY KEY,
    question_id UUID NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    text TEXT NOT NULL,
    correct BOOLEAN NOT NULL,
    position INTEGER NOT NULL,
    CONSTRAINT uq_answers_question_position UNIQUE (question_id, position),
    CONSTRAINT ck_answers_position CHECK (position >= 0)
);

CREATE INDEX idx_answers_question_id ON answers (question_id, position);

CREATE TABLE quiz_generation_jobs (
    id UUID PRIMARY KEY,
    quiz_id UUID NOT NULL UNIQUE REFERENCES quizzes (id) ON DELETE CASCADE,
    course_id UUID NOT NULL,
    owner_id UUID NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    question_count INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL,
    error VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_quiz_generation_jobs_difficulty CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    CONSTRAINT ck_quiz_generation_jobs_status CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED')),
    CONSTRAINT ck_quiz_generation_jobs_question_count CHECK (question_count BETWEEN 5 AND 20)
);

CREATE INDEX idx_quiz_generation_jobs_owner ON quiz_generation_jobs (owner_id, created_at DESC);
CREATE INDEX idx_quiz_generation_jobs_status ON quiz_generation_jobs (status);
