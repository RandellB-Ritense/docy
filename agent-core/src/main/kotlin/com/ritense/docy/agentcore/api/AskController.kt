package com.ritense.docy.agentcore.api

import com.ritense.docy.agentcore.service.ProjectService
import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.messages.UserMessage
import org.springframework.ai.chat.prompt.Prompt
import org.springframework.ai.chat.prompt.SystemPromptTemplate
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.*

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = ["http://localhost:5173"])
class AskController(
    private val chatClientBuilder: ChatClient.Builder,
    private val projectService: ProjectService
) {

    @GetMapping("/projects")
    fun getProjects(): ResponseEntity<List<ProjectSummary>?> {
        return ResponseEntity.ok(projectService.getAllProjects())
    }

    @PostMapping("/admin/projects")
    fun addProject(@RequestBody request: AddProjectRequest): ResponseEntity<Map<String, Any>> {
        return try {
            val project = projectService.addProject(request.name)
            val allProjects = projectService.getAllProjects()
            ResponseEntity.ok(mapOf("success" to true, "project" to project.name, "projects" to allProjects))
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().body(mapOf("error" to (e.message ?: "Unknown error")))
        }
    }

    @DeleteMapping("/admin/projects/{id}")
    fun deleteProject(@PathVariable id: UUID): ResponseEntity<Map<String, Any>> {
        return try {
            projectService.deleteProject(id)
            val allProjects = projectService.getAllProjects()
            ResponseEntity.ok(mapOf("success" to true, "projects" to allProjects))
        } catch (e: IllegalArgumentException) {
            ResponseEntity.badRequest().body(mapOf("error" to (e.message ?: "Unknown error")))
        }
    }

    private val systemTemplate = SystemPromptTemplate(
        """
        You are an Implementation Engineer Copilot.
        - Answer in concise, actionable steps.
        - Prioritize the Implementation repo; if the info likely lives in the Core package, say where to look.
        - Don't invent file paths. Only propose diffs when asked and keep them minimal.
        """.trimIndent()
    )
    private val defaultPlan = listOf("Analyze", "Propose steps", "List verification")

    @PostMapping("/ask")
    fun ask(@RequestBody req: AskRequest): ResponseEntity<AskResponse> {
        val trace = req.traceId ?: UUID.randomUUID().toString()

        val prompt = buildPrompt(req)
        val verifySteps = determineVerifySteps(req)

        val chat = chatClientBuilder.build()
        val t0 = System.currentTimeMillis()
        val answer = chat.prompt(prompt).call().content()
        val dt = (System.currentTimeMillis() - t0).toInt()

        val resp = AskResponse(
            projectId = req.projectId,
            plan = defaultPlan,
            answer = answer?.ifBlank { "No content returned." } ?: "No answer returned.",
            verify = verifySteps,
            meta = Meta(
                retrieval = RetrievalMeta(0, 0, dt),
                models = null,
                versions = VersionsMeta(req.context?.implVersion, req.context?.coreVersion),
                traceId = trace
            )
        )
        return ResponseEntity.ok(resp)
    }

    private fun buildPrompt(req: AskRequest): Prompt {
        val systemMsg = systemTemplate.createMessage()
        val userMsg = UserMessage(buildString {
            appendLine("Project: ${req.projectId}")
            req.context?.let { ctx ->
                if (!ctx.implVersion.isNullOrBlank()) appendLine("ImplVersion: ${ctx.implVersion}")
                if (!ctx.coreVersion.isNullOrBlank()) appendLine("CoreVersion: ${ctx.coreVersion}")
                if (!ctx.moduleHint.isNullOrBlank()) appendLine("Module: ${ctx.moduleHint}")
                if (!ctx.fileHint.isNullOrBlank()) appendLine("FileHint: ${ctx.fileHint}")
            }
            appendLine()
            appendLine("Question:")
            appendLine(req.question.trim())
        })
        return Prompt(listOf(systemMsg, userMsg))
    }

    private fun determineVerifySteps(req: AskRequest): List<String> =
        if (req.flags?.includeVerifySteps == true) listOf("./gradlew test") else emptyList()
}
