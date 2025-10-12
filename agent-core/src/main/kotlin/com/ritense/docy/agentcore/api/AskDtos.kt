package com.ritense.docy.agentcore.api

import java.util.UUID

data class AskRequest(
    val projectId: String,
    val question: String,
    val context: AskContext? = null,
    val limits: AskLimits? = null,
    val flags: AskFlags? = null,
    val user: AskUser? = null,
    val traceId: String? = null
)
data class AskContext(
    val implVersion: String? = null,
    val coreVersion: String? = null,
    val moduleHint: String? = null,
    val fileHint: String? = null,
    val mode: String? = "implementation-first"
)
data class AskLimits(val maxContextChunks: Int? = 12, val maxAnswerTokens: Int? = 1200)
data class AskFlags(val includePatches: Boolean? = true, val includeVerifySteps: Boolean? = true)
data class AskUser(val id: String? = null, val roles: List<String>? = null)

data class Patch(val path: String, val format: String = "unified-diff", val diff: String)
data class Citation(val projectId: String, val repo: String, val version: String, val path: String, val lines: List<Int>)
data class Bridge(val projectId: String, val implSymbol: String, val coreSymbol: String, val relation: String, val implPath: String, val corePath: String)

data class AskResponse(
    val projectId: String,
    val plan: List<String>,
    val answer: String,
    val patches: List<Patch> = emptyList(),
    val verify: List<String> = emptyList(),
    val citations: List<Citation> = emptyList(),
    val bridges: List<Bridge> = emptyList(),
    val meta: Meta
)
data class Meta(
    val retrieval: RetrievalMeta,
    val models: ModelsMeta?,
    val versions: VersionsMeta?,
    val traceId: String?
)
data class RetrievalMeta(val hits: Int, val used: Int, val latencyMs: Int)
data class ModelsMeta(val gen: String, val embed: String)
data class VersionsMeta(val impl: String?, val core: String?)

data class StreamEvent(
    val type: String, // "start", "token", "done", "error"
    val data: Map<String, Any>
)

data class AddProjectRequest(
    val name: String
)

data class ProjectSummary(val id: UUID, val name: String, val slug: String)

