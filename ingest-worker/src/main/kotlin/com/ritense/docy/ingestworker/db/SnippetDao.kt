package com.ritense.docy.ingestworker.db

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.util.*

@Repository
class SnippetDao(private val jdbc: NamedParameterJdbcTemplate) {

    fun deleteBy(projectId: UUID, repoId: UUID, versionId: UUID): Int =
        jdbc.update(
            "DELETE FROM rag.snippet WHERE project_id=:p AND repo_id=:r AND version_id=:v",
            MapSqlParameterSource(mapOf("p" to projectId, "r" to repoId, "v" to versionId))
        )

    fun insertSnippet(
        projectId: UUID,
        repoId: UUID,
        versionId: UUID,
        repoKind: String,
        path: String,
        lang: String,
        module: String?,
        symbol: String?,
        signature: String?,
        visibility: String?,
        lineStart: Int?,
        lineEnd: Int?,
        doc: String?,
        code: String,
        imports: List<String>,
        metadata: String,
        embedding: List<Float>
    ) {
        // Build pgvector literal
        val vecLiteral = buildString {
            append("ARRAY[")
            embedding.forEachIndexed { i, f ->
                if (i > 0) append(',')
                append(f)
            }
            append("]::vector(1024)")
        }

        val sql = """
            INSERT INTO rag.snippet(
              project_id, repo_id, version_id, repo_kind, path, lang, module, symbol, signature, visibility,
              line_start, line_end, doc, code, imports, metadata, embedding
            )
            VALUES (
              :project_id, :repo_id, :version_id, :repo_kind, :path, :lang, :module, :symbol, :signature, :visibility,
              :line_start, :line_end, :doc, :code, :imports, CAST(:metadata AS jsonb), $vecLiteral
            )
        """.trimIndent()

        val params = MapSqlParameterSource()
            .addValue("project_id", projectId)
            .addValue("repo_id", repoId)
            .addValue("version_id", versionId)
            .addValue("repo_kind", repoKind)
            .addValue("path", path)
            .addValue("lang", lang)
            .addValue("module", module)
            .addValue("symbol", symbol)
            .addValue("signature", signature)
            .addValue("visibility", visibility)
            .addValue("line_start", lineStart)
            .addValue("line_end", lineEnd)
            .addValue("doc", doc)
            .addValue("code", code)
            .addValue("imports", imports.toTypedArray()) // text[]
            .addValue("metadata", metadata)

        jdbc.update(sql, params)
    }
}