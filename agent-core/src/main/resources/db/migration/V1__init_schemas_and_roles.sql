-- Project Registry (app.*)
CREATE TABLE IF NOT EXISTS app.workspace
(
    id         UUID PRIMARY KEY     DEFAULT uuid_generate_v4(),
    name       TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS app.project
(
    id           UUID PRIMARY KEY     DEFAULT uuid_generate_v4(),
    workspace_id UUID        NOT NULL REFERENCES app.workspace (id) ON DELETE CASCADE,
    name         TEXT        NOT NULL,
    slug         TEXT        NOT NULL UNIQUE,
    visibility   TEXT        NOT NULL CHECK (visibility IN ('private', 'internal')),
    settings     JSONB       NOT NULL DEFAULT '{}',
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS app.repo
(
    id             UUID PRIMARY KEY     DEFAULT uuid_generate_v4(),
    project_id     UUID        NOT NULL REFERENCES app.project (id) ON DELETE CASCADE,
    kind           TEXT        NOT NULL CHECK (kind IN ('implementation', 'core')),
    name           TEXT        NOT NULL,
    vcs_url        TEXT        NOT NULL,
    default_branch TEXT        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS app.version
(
    id         UUID PRIMARY KEY     DEFAULT uuid_generate_v4(),
    repo_id    UUID        NOT NULL REFERENCES app.repo (id) ON DELETE CASCADE,
    label      TEXT        NOT NULL,
    git_ref    TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (repo_id, label)
);

CREATE TABLE IF NOT EXISTS app.access
(
    user_id    TEXT   NOT NULL,
    project_id UUID   NOT NULL REFERENCES app.project (id) ON DELETE CASCADE,
    roles      TEXT[] NOT NULL,
    PRIMARY KEY (user_id, project_id)
);

CREATE TABLE IF NOT EXISTS app.secrets
(
    id            UUID PRIMARY KEY     DEFAULT uuid_generate_v4(),
    project_id    UUID        NOT NULL REFERENCES app.project (id) ON DELETE CASCADE,
    type          TEXT        NOT NULL,
    scope_repo_id UUID        NULL REFERENCES app.repo (id) ON DELETE CASCADE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    secret        TEXT        NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_repo_project ON app.repo (project_id);
CREATE INDEX IF NOT EXISTS idx_version_repo ON app.version (repo_id);

-- RAG (rag.*)
CREATE TABLE IF NOT EXISTS rag.snippet
(
    id         BIGSERIAL PRIMARY KEY,
    project_id UUID  NOT NULL REFERENCES app.project (id) ON DELETE CASCADE,
    repo_id    UUID  NOT NULL REFERENCES app.repo (id) ON DELETE CASCADE,
    version_id UUID  NOT NULL REFERENCES app.version (id) ON DELETE CASCADE,

    repo_kind  TEXT  NOT NULL CHECK (repo_kind IN ('implementation', 'core')),
    path       TEXT  NOT NULL,
    lang       TEXT  NOT NULL,
    module     TEXT,
    symbol     TEXT,
    signature  TEXT,
    visibility TEXT,
    line_start INT,
    line_end   INT,
    doc        TEXT,
    code       TEXT  NOT NULL,
    imports    TEXT[],
    metadata   JSONB NOT NULL DEFAULT '{}',
    embedding  VECTOR(1024) -- Mistral embeddings
);

CREATE INDEX IF NOT EXISTS idx_snippet_proj ON rag.snippet (project_id);
CREATE INDEX IF NOT EXISTS idx_snippet_repo ON rag.snippet (repo_id);
CREATE INDEX IF NOT EXISTS idx_snippet_version ON rag.snippet (version_id);
CREATE INDEX IF NOT EXISTS idx_snippet_path ON rag.snippet (project_id, path);
CREATE INDEX IF NOT EXISTS idx_snippet_lang ON rag.snippet (project_id, lang);

-- Vector index (requires pgvector extension from bootstrap)
DROP INDEX IF EXISTS idx_snippet_embedding;
CREATE INDEX idx_snippet_embedding
    ON rag.snippet USING ivfflat (embedding vector_cosine_ops) WITH (lists = 200);

-- Full-text fallback
DROP INDEX IF EXISTS idx_snippet_fts;
CREATE INDEX idx_snippet_fts
    ON rag.snippet USING GIN (to_tsvector('english', coalesce(doc, '') || ' ' || code));

CREATE TABLE IF NOT EXISTS rag.bridge
(
    id              BIGSERIAL PRIMARY KEY,
    project_id      UUID NOT NULL REFERENCES app.project (id) ON DELETE CASCADE,
    impl_repo_id    UUID NOT NULL REFERENCES app.repo (id) ON DELETE CASCADE,
    core_repo_id    UUID NOT NULL REFERENCES app.repo (id) ON DELETE CASCADE,
    impl_version_id UUID NOT NULL REFERENCES app.version (id) ON DELETE CASCADE,
    core_version_id UUID NOT NULL REFERENCES app.version (id) ON DELETE CASCADE,

    impl_symbol     TEXT NOT NULL,
    impl_path       TEXT NOT NULL,
    core_symbol     TEXT NOT NULL,
    core_path       TEXT NOT NULL,
    relation        TEXT NOT NULL CHECK (relation IN ('calls', 'wraps', 'implements', 'extends')),
    evidence        JSONB
);

CREATE INDEX IF NOT EXISTS idx_bridge_proj ON rag.bridge (project_id);
CREATE INDEX IF NOT EXISTS idx_bridge_impl_symbol ON rag.bridge (project_id, impl_symbol);
CREATE INDEX IF NOT EXISTS idx_bridge_core_symbol ON rag.bridge (project_id, core_symbol);

CREATE TABLE IF NOT EXISTS rag.answer_log
(
    id         BIGSERIAL PRIMARY KEY,
    trace_id   TEXT        NOT NULL,
    project_id UUID        NOT NULL REFERENCES app.project (id) ON DELETE CASCADE,
    user_id    TEXT,
    request    JSONB       NOT NULL,
    response   JSONB       NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);