-- InterviewPrep AI: Live Coding Round. Initial schema. See docs/LLD.md section 3.

create table users (
    id            uuid primary key,
    email         varchar(254) not null unique,
    password_hash varchar(255) not null,
    name          varchar(100) not null,
    role          varchar(20)  not null,
    created_at    timestamptz  not null
);

-- ---------------------------------------------------------------- problem bank
create table problems (
    id                        uuid primary key,
    slug                      varchar(100) not null unique,
    title                     varchar(200) not null,
    statement                 text         not null,
    constraints_md            text         not null,
    difficulty                varchar(10)  not null,
    tags                      jsonb        not null,
    time_limit_ms             int          not null,
    memory_limit_mb           int          not null,
    comparator_type           varchar(30)  not null,
    reference_solution        text         not null,
    reference_language        varchar(20)  not null,
    reference_approach        text         not null,
    expected_time_complexity  varchar(50),
    expected_space_complexity varchar(50),
    hints                     jsonb        not null,
    follow_ups                jsonb        not null,
    status                    varchar(20)  not null,
    validation_status         varchar(20)  not null,
    validation_message        text,
    validated_at              timestamptz,
    version                   bigint       not null default 0,
    created_at                timestamptz  not null,
    updated_at                timestamptz  not null
);
create index problems_difficulty_status_idx on problems (difficulty, status);
create index problems_tags_idx on problems using gin (tags);

create table test_cases (
    id              uuid primary key,
    problem_id      uuid        not null references problems (id) on delete cascade,
    input           text        not null,
    expected_output text        not null,
    is_sample       boolean     not null,
    order_no        int         not null,
    created_at      timestamptz not null,
    unique (problem_id, order_no)
);

create table starter_code (
    id          uuid primary key,
    problem_id  uuid        not null references problems (id) on delete cascade,
    language    varchar(20) not null,
    code        text        not null,
    driver_code text,
    created_at  timestamptz not null,
    unique (problem_id, language)
);

-- ---------------------------------------------------------------- sessions
create table coding_sessions (
    id                       uuid primary key,
    user_id                  uuid         not null references users (id),
    problem_id               uuid         not null references problems (id),
    language                 varchar(20)  not null,
    difficulty               varchar(10)  not null,
    requested_topic          varchar(50),
    target_company           varchar(100),
    phase                    varchar(20)  not null,
    phase_changed_at         timestamptz  not null,
    started_at               timestamptz  not null,
    ends_at                  timestamptz  not null,
    ended_at                 timestamptz,
    end_reason               varchar(20),
    duration_limit_min       int          not null,
    hints_used               int          not null default 0,
    max_hint_level           int          not null default 0,
    run_count                int          not null default 0,
    submit_count             int          not null default 0,
    approach_summary         text,
    conversation_summary     text,
    summarized_message_count int          not null default 0,
    latest_code              text,
    warned_15                boolean      not null default false,
    warned_5                 boolean      not null default false,
    evaluation_status        varchar(20)  not null default 'NONE',
    final_verdict            varchar(20),
    created_at               timestamptz  not null
);
create index coding_sessions_user_idx on coding_sessions (user_id, created_at desc);
-- Invariant: a user has at most one interview in progress. Enforced by the database, so it holds under races.
create unique index coding_sessions_one_active_per_user
    on coding_sessions (user_id) where phase in ('INTRO', 'APPROACH', 'CODING', 'REVIEW');
-- The timer job scans only active sessions.
create index coding_sessions_active_idx
    on coding_sessions (ends_at) where phase in ('INTRO', 'APPROACH', 'CODING', 'REVIEW');

create table session_messages (
    id         uuid primary key,
    session_id uuid        not null references coding_sessions (id) on delete cascade,
    role       varchar(10) not null,
    content    text        not null,
    phase      varchar(20) not null,
    created_at timestamptz not null
);
create index session_messages_session_idx on session_messages (session_id, created_at);

create table code_snapshots (
    id         uuid primary key,
    session_id uuid        not null references coding_sessions (id) on delete cascade,
    code       text        not null,
    code_hash  varchar(64) not null,
    trigger_type varchar(10) not null,
    created_at timestamptz not null
);
create index code_snapshots_session_idx on code_snapshots (session_id, created_at);

create table hint_usages (
    id         uuid primary key,
    session_id uuid        not null references coding_sessions (id) on delete cascade,
    level      int         not null,
    content    text        not null,
    created_at timestamptz not null,
    unique (session_id, level)
);

-- ---------------------------------------------------------------- submissions
create table submissions (
    id              uuid primary key,
    session_id      uuid references coding_sessions (id) on delete cascade, -- null for VALIDATION runs
    problem_id      uuid        not null references problems (id) on delete cascade,
    user_id         uuid        not null references users (id),
    type            varchar(12) not null,
    language        varchar(20) not null,
    code            text        not null,
    status          varchar(10) not null,
    overall_verdict varchar(30),
    passed_count    int,
    total_count     int,
    compile_output  text,
    attempts        int         not null default 1,
    created_at      timestamptz not null,
    started_at      timestamptz,
    completed_at    timestamptz
);
create index submissions_session_idx on submissions (session_id, created_at desc);
-- Invariant: one in-flight execution per session. Two concurrent Run clicks can't both enqueue.
create unique index submissions_one_inflight_per_session
    on submissions (session_id) where status in ('QUEUED', 'RUNNING') and session_id is not null;
-- The sweeper scans only in-flight rows.
create index submissions_inflight_idx on submissions (created_at) where status in ('QUEUED', 'RUNNING');

create table submission_results (
    id            uuid primary key,
    submission_id uuid        not null references submissions (id) on delete cascade,
    test_case_id  uuid        not null,
    order_no      int         not null,
    is_hidden     boolean     not null,
    verdict       varchar(30) not null,
    runtime_ms    bigint,
    memory_kb     bigint,
    stdout        text,
    stderr        text,
    message       varchar(500),
    created_at    timestamptz not null,
    unique (submission_id, test_case_id)
);

-- ---------------------------------------------------------------- evaluation
create table evaluations (
    id             uuid primary key,
    session_id     uuid         not null unique references coding_sessions (id) on delete cascade,
    status         varchar(10)  not null,
    scores_json    jsonb,
    stats_json     jsonb,
    overall_score  numeric(3, 2),
    verdict        varchar(20),
    strengths      jsonb,
    improvements   jsonb,
    weak_topics    jsonb,
    summary        text,
    generated_by   varchar(100),
    created_at     timestamptz  not null,
    completed_at   timestamptz
);

create table topic_mastery (
    id                uuid primary key,
    user_id           uuid          not null references users (id) on delete cascade,
    topic             varchar(50)   not null,
    attempts          int           not null default 0,
    struggles         int           not null default 0,
    streak            int           not null default 0,
    mastery_score     numeric(5, 2) not null default 0,
    last_practiced_at timestamptz,
    next_review_at    timestamptz,
    created_at        timestamptz   not null,
    unique (user_id, topic)
);
