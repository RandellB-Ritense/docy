package com.ritense.docy.ingestworker.db

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.util.*

@Repository
class BridgeDao(private val jdbc: JdbcTemplate) {

    fun insertBridge(bridge: Bridge): Long {
        val sql = """
            INSERT INTO rag.bridge
            (project_id, impl_repo_id, core_repo_id, impl_version_id, core_version_id,
             impl_symbol, impl_path, core_symbol, core_path, relation, evidence)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?::text, ?::jsonb)
            RETURNING id
        """.trimIndent()

        return jdbc.queryForObject(
            sql,
            Long::class.java,
            bridge.projectId,
            bridge.implRepoId,
            bridge.coreRepoId,
            bridge.implVersionId,
            bridge.coreVersionId,
            bridge.implSymbol,
            bridge.implPath,
            bridge.coreSymbol,
            bridge.corePath,
            bridge.relation,
            bridge.evidence
        ) ?: throw IllegalStateException("Failed to insert bridge")
    }

    fun deleteBridgesByVersion(projectId: UUID, implVersionId: UUID): Int {
        val sql = """
            DELETE FROM rag.bridge
            WHERE project_id = ? AND impl_version_id = ?
        """.trimIndent()

        return jdbc.update(sql, projectId, implVersionId)
    }

    fun findBridgesBySymbol(projectId: UUID, symbol: String): List<Bridge> {
        val sql = """
            SELECT id, project_id, impl_repo_id, core_repo_id, impl_version_id, core_version_id,
                   impl_symbol, impl_path, core_symbol, core_path, relation, evidence::text
            FROM rag.bridge
            WHERE project_id = ? AND (impl_symbol = ? OR core_symbol = ?)
        """.trimIndent()

        return jdbc.query(sql, { rs, _ ->
            Bridge(
                id = rs.getLong("id"),
                projectId = UUID.fromString(rs.getString("project_id")),
                implRepoId = UUID.fromString(rs.getString("impl_repo_id")),
                coreRepoId = UUID.fromString(rs.getString("core_repo_id")),
                implVersionId = UUID.fromString(rs.getString("impl_version_id")),
                coreVersionId = UUID.fromString(rs.getString("core_version_id")),
                implSymbol = rs.getString("impl_symbol"),
                implPath = rs.getString("impl_path"),
                coreSymbol = rs.getString("core_symbol"),
                corePath = rs.getString("core_path"),
                relation = rs.getString("relation"),
                evidence = rs.getString("evidence")
            )
        }, projectId, symbol, symbol)
    }
}

data class Bridge(
    val id: Long? = null,
    val projectId: UUID,
    val implRepoId: UUID,
    val coreRepoId: UUID,
    val implVersionId: UUID,
    val coreVersionId: UUID,
    val implSymbol: String,
    val implPath: String,
    val coreSymbol: String,
    val corePath: String,
    val relation: String, // 'calls', 'wraps', 'implements', 'extends'
    val evidence: String? = null // JSON
)
