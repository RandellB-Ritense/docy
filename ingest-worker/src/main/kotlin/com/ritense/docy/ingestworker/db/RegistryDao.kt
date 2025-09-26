package com.ritense.docy.ingestworker.db

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.*

data class Ids(val projectId: UUID, val repoId: UUID, val versionId: UUID)

@Repository
class RegistryDao(private val jdbc: JdbcTemplate) {

    fun ensureProjectRepoVersion(projectSlug: String, repoKind: String, versionLabel: String): Ids {
        val workspaceId = ensureDefaultWorkspace()

        val projectId = selectUuid("SELECT id FROM app.project WHERE slug = ?", projectSlug)
            ?: run {
                val id = UUID.randomUUID()
                jdbc.update(
                    "INSERT INTO app.project (id, workspace_id, name, slug, visibility) VALUES (?,?,?,?, 'private')",
                    id, workspaceId, projectSlug, projectSlug
                )
                id
            }

        val repoId = selectUuid(
            "SELECT id FROM app.repo WHERE project_id = ? AND kind = ?",
            projectId, repoKind
        ) ?: run {
            val id = UUID.randomUUID()
            jdbc.update(
                "INSERT INTO app.repo (id, project_id, kind, name, vcs_url, default_branch) VALUES (?,?,?,?,?,?)",
                id, projectId, repoKind, "$projectSlug-$repoKind", "local", "main"
            )
            id
        }

        val versionId = selectUuid(
            "SELECT id FROM app.version WHERE repo_id = ? AND label = ?",
            repoId, versionLabel
        ) ?: run {
            val id = UUID.randomUUID()
            jdbc.update(
                "INSERT INTO app.version (id, repo_id, label, git_ref) VALUES (?,?,?,?)",
                id, repoId, versionLabel, versionLabel
            )
            id
        }

        return Ids(projectId, repoId, versionId)
    }

    private fun ensureDefaultWorkspace(): UUID {
        val existing = selectUuid("SELECT id FROM app.workspace ORDER BY created_at LIMIT 1")
        if (existing != null) return existing
        val id = UUID.randomUUID()
        jdbc.update("INSERT INTO app.workspace (id, name) VALUES (?, ?)", id, "default")
        return id
    }

    private fun selectUuid(sql: String, vararg params: Any): UUID? =
        jdbc.query(sql, { rs, _ -> rs.getObject(1, UUID::class.java) }, *params).firstOrNull()
}