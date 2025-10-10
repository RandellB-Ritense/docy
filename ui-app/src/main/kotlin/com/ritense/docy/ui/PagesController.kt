package com.ritense.docy.ui

import org.springframework.http.MediaType
import org.springframework.http.codec.ServerSentEvent
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.*
import reactor.core.publisher.Flux
import java.util.UUID

@Controller
class PagesController(private val agent: AgentCoreClient) {

    @GetMapping("/")
    fun index(model: Model): String {
        model.addAttribute("projects", listOf("orders-app", "billing-app")) // placeholder
        return "index"
    }

    @PostMapping("/ask")
    fun ask(
        @RequestParam projectId: String,
        @RequestParam question: String,
        model: Model
    ): String {
        val traceId = UUID.randomUUID().toString()
        model.addAttribute("projectId", projectId)
        model.addAttribute("question", question)
        model.addAttribute("traceId", traceId)
        return "fragments/answer :: stream"
    }

    @GetMapping("/ask/stream", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    @ResponseBody
    fun askStream(
        @RequestParam projectId: String,
        @RequestParam question: String,
        @RequestParam traceId: String
    ): Flux<ServerSentEvent<Map<String, Any?>>> {
        return agent.askStream(projectId, question, traceId)
            .map { event ->
                val data = event.data
                ServerSentEvent.builder<Map<String, Any?>>()
                    .id(traceId)
                    .event(event.type)
                    .data(data)
                    .build()
            }
            .onErrorResume { ex ->
                val errData = mapOf("message" to (ex.message ?: "Unknown error"), "traceId" to traceId)
                Flux.just(
                    ServerSentEvent.builder<Map<String, Any?>>()
                        .id(traceId)
                        .event("error")
                        .data(errData)
                        .build()
                )
            }
    }
}
