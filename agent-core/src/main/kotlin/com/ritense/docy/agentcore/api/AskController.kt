package com.ritense.docy.agentcore.api

import org.springframework.ai.chat.client.ChatClient
import org.springframework.ai.chat.messages.UserMessage
import org.springframework.ai.chat.prompt.Prompt
import org.springframework.ai.chat.prompt.SystemPromptTemplate
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import reactor.core.publisher.Flux
import java.util.*

@RestController
@RequestMapping("/api")
class AskController(private val chatClientBuilder: ChatClient.Builder) {

    private val systemTemplate = SystemPromptTemplate(
        """
        You are an Implementation Engineer Copilot.
        - Answer in concise, actionable steps.
        - Prioritize the Implementation repo; if the info likely lives in the Core package, say where to look.
        - Don't invent file paths. Only propose diffs when asked and keep them minimal.
        """.trimIndent()
    )

    @PostMapping("/ask")
    fun ask(@RequestBody req: AskRequest): ResponseEntity<AskResponse> {
        val trace = req.traceId ?: UUID.randomUUID().toString()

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

        val chat = chatClientBuilder.build()
        val t0 = System.currentTimeMillis()
        val answer = chat.prompt(Prompt(listOf(systemMsg, userMsg))).call().content()
        val dt = (System.currentTimeMillis() - t0).toInt()

        val resp = AskResponse(
            projectId = req.projectId,
            plan = listOf("Analyze", "Propose steps", "List verification"),
            answer = answer?.ifBlank { "No content returned." } ?: "No answer returned.",
            verify = if (req.flags?.includeVerifySteps == true) listOf("./gradlew test") else emptyList(),
            meta = Meta(
                retrieval = RetrievalMeta(0, 0, dt),
                models = ModelsMeta(gen = "mistral-large-latest", embed = "mistral-embed"),
                versions = VersionsMeta(req.context?.implVersion, req.context?.coreVersion),
                traceId = trace
            )
        )
        return ResponseEntity.ok(resp)
    }

    @PostMapping("/ask/stream", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun askStream(@RequestBody req: AskRequest): Flux<StreamEvent> {
        val trace = req.traceId ?: UUID.randomUUID().toString()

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

        val chat = chatClientBuilder.build()

        return Flux.create { sink ->
            try {
                // Send start event
                sink.next(
                    StreamEvent(
                        type = "start",
                        data = mapOf(
                            "traceId" to trace,
                            "projectId" to req.projectId
                        )
                    )
                )

                // Stream tokens
                val t0 = System.currentTimeMillis()
                chat.prompt(Prompt(listOf(systemMsg, userMsg)))
                    .stream()
                    .content()
                    .subscribe(
                        { token ->
                            sink.next(StreamEvent(type = "token", data = mapOf("content" to token)))
                        },
                        { error ->
                            sink.next(
                                StreamEvent(
                                    type = "error",
                                    data = mapOf("message" to (error.message ?: "Unknown error"))
                                )
                            )
                            sink.complete()
                        },
                        {
                            val dt = (System.currentTimeMillis() - t0).toInt()
                            // Send completion event
                            sink.next(
                                StreamEvent(
                                    type = "done",
                                    data = mapOf(
                                        "traceId" to trace,
                                        "latencyMs" to dt,
                                        "model" to "mistral-large-latest"
                                    )
                                )
                            )
                            sink.complete()
                        }
                    )
            } catch (e: Exception) {
                sink.next(
                    StreamEvent(
                        type = "error",
                        data = mapOf("message" to (e.message ?: "Unknown error"))
                    )
                )
                sink.complete()
            }
        }
    }
}