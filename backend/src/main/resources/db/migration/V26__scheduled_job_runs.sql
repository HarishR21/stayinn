create table scheduled_job_run (
    id uuid primary key,
    job_name text not null check (job_name in ('PAYMENT_HOLDS','DATE_CHANGE_HOLDS','NO_SHOWS',
        'NOTIFICATIONS','AUTH_CLEANUP','INVENTORY','RECONCILIATION')),
    origin text not null check (origin in ('STARTUP','SCHEDULED','MANUAL')),
    requested_by uuid references account(id),
    started_at timestamptz not null,
    finished_at timestamptz,
    duration_ms bigint check (duration_ms >= 0),
    outcome text not null check (outcome in ('RUNNING','SUCCEEDED','PARTIAL','FAILED','INTERRUPTED')),
    processed integer not null default 0 check (processed >= 0),
    skipped integer not null default 0 check (skipped >= 0),
    failed integer not null default 0 check (failed >= 0),
    check ((origin='MANUAL')=(requested_by is not null)),
    check ((outcome='RUNNING')=(finished_at is null)),
    check ((outcome='RUNNING')=(duration_ms is null))
);
create index scheduled_job_history on scheduled_job_run(job_name,started_at desc);
create index unfinished_jobs on scheduled_job_run(started_at) where outcome='RUNNING';
