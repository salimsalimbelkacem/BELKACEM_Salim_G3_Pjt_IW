create table ai_audits (
    id uuid primary key,
    operation varchar(30) not null,
    reference_id uuid,
    quiz_id uuid,
    provider varchar(40),
    model varchar(100),
    status varchar(20) not null,
    question_count integer,
    token_count integer,
    latency_ms bigint not null,
    error varchar(1000),
    created_at timestamp with time zone not null
);

create index idx_ai_audits_created on ai_audits (created_at desc);
create index idx_ai_audits_operation on ai_audits (operation, created_at desc);
create index idx_ai_audits_reference on ai_audits (reference_id);
