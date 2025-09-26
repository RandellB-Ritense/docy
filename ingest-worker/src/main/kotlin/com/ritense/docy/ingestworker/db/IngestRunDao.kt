package com.ritense.docy.ingestworker.db

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.*

@Repository
class IngestRunDao(private val jdbc: JdbcTemplate) {
    fun start(projectId: UUID, repoId: UUID, versionId: UUID, note: String?): UUID {
        val id = UUID.randomUUID()
        jdbc.update(
            "INSERT INTO app.ingest_run (id, project_id, repo_id, version_id, status, note) VALUES (?,?,?,?, 'running', ?)",
            id, projectId, repoId, versionId, note
        )
        return id
    }
    fun updateStats(id: UUID, files: Int, chunks: Int, embedded: Int) {
        jdbc.update("UPDATE app.ingest_run SET files=?, chunks=?, embedded=? WHERE id=?",
            files, chunks, embedded, id)
    }
    fun finish(id: UUID, ok: Boolean) {
        jdbc.update("UPDATE app.ingest_run SET status=?, finished_at=now() WHERE id=?",
            if (ok) "succeeded" else "failed", id)
    }
}