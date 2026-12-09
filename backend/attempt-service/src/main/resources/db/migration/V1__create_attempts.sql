create table attempts (
    id uuid primary key,
    quiz_id uuid not null,
    course_id uuid not null,
    quiz_owner_id uuid not null,
    student_id uuid not null,
    quiz_title varchar(200) not null,
    total_questions integer not null,
    correct_answers integer not null,
    score numeric(5, 2) not null,
    submitted_at timestamp with time zone not null
);

create index idx_attempts_student_submitted on attempts (student_id, submitted_at desc);
create index idx_attempts_quiz_submitted on attempts (quiz_id, submitted_at desc);
create index idx_attempts_quiz_owner on attempts (quiz_owner_id);

create table attempt_answers (
    id uuid primary key,
    attempt_id uuid not null references attempts (id) on delete cascade,
    question_id uuid not null,
    position integer not null,
    prompt text not null,
    selected_answer_id uuid not null,
    selected_answer_text text not null,
    correct_answer_id uuid not null,
    correct_answer_text text not null,
    explanation text,
    correct boolean not null,
    constraint uq_attempt_answers_attempt_question unique (attempt_id, question_id)
);

create index idx_attempt_answers_attempt on attempt_answers (attempt_id);
create index idx_attempt_answers_question_correct on attempt_answers (question_id, correct);
