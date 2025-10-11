---
apply: always
---

# Project Guidelines

# Important
- This project is **not** a production-ready solution.
- This is a dynamic file and should be updated when a taks is finnished.
- This document should be updated by the ai assistant/agent.

## Overview
This project implements a **backend-rendered Retrieval-Augmented Generation (RAG) assistant** for implementation engineers.  
It helps developers explore and extend large codebases using AI-assisted search, planning, and code understanding.

### Architecture Summary
| Module | Description | Status |
|---------|--------------|--------|
| **agent-core** | Spring Boot backend API. Handles `/api/ask`, streams responses from Mistral, will later query RAG. | ✅ working |
| **ui-app** | Backend-rendered HTMX UI for engineers to ask questions. | ✅ working |
| **ingest-worker** | CLI app that indexes repos into Postgres + pgvector. | ✅ working |

**Tech Stack**
- Kotlin 21, Gradle 8.14
- Spring Boot 3.3.x
- Spring AI 0.8+ (Mistral + Ollama starters)
- PostgreSQL 16 + pgvector
- HTMX + Thymeleaf
- Mistral models for chat (`mistral-large-latest`)
- Ollama for embeddings (runs on localhost:11434)
- JGit 6.10 for Git repository operations

---

## Current Focus
### 🎯 Ingest Worker (MVP)
Indexes local repositories into the vector database for later retrieval.

**Responsibilities**
- Scan a project directory (`src/...`) or clone from Git URL.
- Chunk code/docs.
- Embed text with Ollama.
- Insert snippets into `rag.snippet`.
- Record ingestion metadata in `app.ingest_run`.
- Build cross-repo bridges between implementation and core repositories.

**Key Classes**
| Class | Purpose |
|--------|----------|
| `IngestWorkerApplication` | Boot entrypoint |
| `IngestRunner` | CLI argument parser, orchestrates Git cloning or local directory usage |
| `IngestService` | Coordinates scanning, embedding, DB inserts, and bridge building |
| `GitCloner` | Clones Git repositories to temporary directories |
| `BridgeBuilder` | Analyzes cross-repo symbol relations between implementation and core repositories |
| `FileScanner` / `SimpleChunker` | File traversal and chunk splitting (integrated in IngestService) |
| `Embedder` | Calls Ollama embeddings via Spring AI (`@Qualifier("ollamaEmbeddingModel")`) |
| `RegistryDao` | Ensures `workspace` / `project` / `repo` / `version` rows exist |
| `SnippetDao` | Inserts rows into `rag.snippet` |
| `IngestRunDao` | Tracks ingestion runs for progress logs |
| `BridgeDao` | Manages cross-repo symbol relationships in `rag.bridge` |

---

## Database
Two schemas are used:

### Schema `app`
| Table | Purpose |
|--------|----------|
| `workspace` | Tenant container |
| `project` | Logical product |
| `repo` | Source repository |
| `version` | Repo version |
| `ingest_run` | Audit log for ingestion jobs |

### Schema `rag`
| Table | Purpose |
|--------|----------|
| `snippet` | Embedded text chunks |
| `bridge` | Cross-repo symbol relationships (calls, extends, implements) |
| `answer_log` | Query history (optional) |

**Extensions required**
```sql
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS vector;
CREATE SCHEMA IF NOT EXISTS app;
CREATE SCHEMA IF NOT EXISTS rag;
```

---

## Environment

### Prerequisites
- **Ollama** must be running on `localhost:11434` for embeddings
- **PostgreSQL 16** with pgvector extension

### `.env`
```dotenv
MISTRALAI_API_KEY=sk-xxxxxxxx
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/docy
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=postgres
```

### `docker-compose.yml`
```yaml
version: "3.9"
services:
  db:
    image: postgres:16
    restart: always
    environment:
      POSTGRES_USER: postgres
      POSTGRES_PASSWORD: postgres
      POSTGRES_DB: docy
    ports:
      - "5432:5432"
    volumes:
      - ./data:/var/lib/postgresql/data
      - ./db/init:/docker-entrypoint-initdb.d
```

---

## Usage

### 1️⃣  Migrate Database
```bash
./gradlew :agent-core:flywayMigrate
```
or  
`./gradlew :agent-core:bootRun` (Flyway runs on startup)

### 2️⃣  Run Ingest Worker

#### Using Local Directory
```bash
export MISTRALAI_API_KEY=sk-...
./gradlew :ingest-worker:bootRun \
  --args="--project=orders-app --repoKind=implementation --version=impl@dev \
          --dir=/abs/path/to/repo --include=src --exts=kt,java,md \
          --maxLines=200 --overlap=20"
```

#### Using Git URL
```bash
export MISTRALAI_API_KEY=sk-...
./gradlew :ingest-worker:bootRun \
  --args="--project=orders-app --repoKind=implementation --version=impl@dev \
          --gitUrl=https://github.com/org/repo.git --branch=main \
          --gitUsername=user --gitPassword=token \
          --include=src --exts=kt,java,md \
          --maxLines=200 --overlap=20"
```

#### With Cross-Repo Bridge Building
```bash
export MISTRALAI_API_KEY=sk-...
./gradlew :ingest-worker:bootRun \
  --args="--project=orders-app --repoKind=implementation --version=impl@dev \
          --gitUrl=https://github.com/org/orders-impl.git --branch=main \
          --coreGitUrl=https://github.com/org/orders-core.git --coreBranch=main \
          --coreVersion=core@v1.0 \
          --gitUsername=user --gitPassword=token \
          --include=src --exts=kt,java,md \
          --maxLines=200 --overlap=20 --buildBridges=true"
```

**Expected output**
```
Cloning implementation repo (commit: abc123) to /tmp/docy-clone-xyz
Cloning core repo (commit: def456) to /tmp/docy-clone-abc
Ingest start: project=orders-app repoKind=implementation version=impl@dev dir=/tmp/docy-clone-xyz
Deleted 0 existing snippets
Found 87 files to index
Building cross-repo bridges...
Built 45 cross-repo bridges
Ingest done: files=87, chunks=432, embedded=432, bridges=45, time=6200 ms
Cleaning up cloned repositories
```

---

## Future Admin UI (Planned)
A page in `ui-app` will allow admins to:
- Register a new project/repo/version.
- Trigger ingestion (calls worker).
- View progress from `app.ingest_run`.

The worker is intentionally CLI-first but all logic is exposed in DAOs + service for easy REST or queue integration.

---

## Developer Notes
- Run each module separately in IntelliJ:
    - `UiApplication.kt` → port 8080
    - `AgentCoreApplication.kt` → port 8081
    - `IngestWorkerApplication.kt` → CLI
- `.env` is auto-loaded via `spring-dotenv`.
- The JetBrains AI Assistant can read this doc to understand system context.

---

## Next Steps
1. ✅ Verify migrations (schemas `app`, `rag` exist).
2. ✅ Confirm `MISTRALAI_API_KEY` and embedding works.
3. ✅ Add `JGit` clone support for `--gitUrl`.
4. ✅ Add `BridgeBuilder` pass for cross-repo relations.
5. ✅ Enable `/api/ask/stream` SSE for live token output (start/token/done/error events).
6. ✅ Wire HTMX UI to consume the streaming endpoint and display incremental answers (EventSource + incremental DOM updates).
7. ✅ Integrate embeddings API in `Embedder` service (switched from Mistral to Ollama).
8. ⏭ Configure correct Ollama embedding model in `application.yml` (replace `mistral-embed` with `nomic-embed-text` or similar).
9. ⏭ Test full ingestion pipeline with real repositories.
10. ⏭ Add automated/UI smoke tests for the streaming ask flow (both happy path and error fallback).
11. ⏭ Begin RAG retriever in `agent-core` that queries `rag.snippet` by semantic similarity.

---

## Ownership Transfer
**You are safe to continue development using IntelliJ Ultimate + JetBrains AI Assistant.**

Focus areas for continuation:
- Complete Ingest Worker testing.
- Begin building the Admin UI under `/admin/projects`.
- Ensure every ingestion is recorded in `app.ingest_run` with success/failure metrics.
- Begin RAG retriever in `agent-core` that queries `rag.snippet` by `project_id`.

For any contributor:
1. Load `.env`.
2. Run `docker compose up`.
3. Start `agent-core` and `ui-app`.
4. Run `ingest-worker` on a local repo or Git URL.
5. Query via the UI — the docy will start grounding answers.

---

*Last synced: 2025-10-12 (Ingest Worker completed with Ollama embeddings)*
