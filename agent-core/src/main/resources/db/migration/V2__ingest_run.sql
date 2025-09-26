CREATE TABLE IF NOT EXISTS app.ingest_run
(
    id          UUID PRIMARY KEY,
    project_id  UUID        NOT NULL REFERENCES app.project (id) ON DELETE CASCADE,
    repo_id     UUID        NOT NULL REFERENCES app.repo (id) ON DELETE CASCADE,
    version_id  UUID        NOT NULL REFERENCES app.version (id) ON DELETE CASCADE,
    started_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at TIMESTAMPTZ,
    status      TEXT        NOT NULL CHECK (status IN ('running', 'succeeded', 'failed')),
    files       INT         NOT NULL DEFAULT 0,
    chunks      INT         NOT NULL DEFAULT 0,
    embedded    INT         NOT NULL DEFAULT 0,
    note        TEXT
);

CREATE INDEX IF NOT EXISTS idx_ingest_run_project ON app.ingest_run (project_id, started_at DESC);