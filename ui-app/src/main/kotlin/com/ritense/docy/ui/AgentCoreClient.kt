package com.ritense.docy.ui

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.ParameterizedTypeReference
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.BodyInserters
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import java.util.*

@Configuration
class WebClientConfig(@Value("\${agentcore.base-url}") private val baseUrl: String) {
    @Bean fun agentCoreWebClient(): WebClient = WebClient.builder().baseUrl(baseUrl).build()
}

@Component
class AgentCoreClient(private val client: WebClient) {
    fun ask(projectId: String, question: String): Map<*, *> {
        val payload = buildPayload(projectId, question, UUID.randomUUID().toString())
        return client.post().uri("/api/ask")
            .contentType(MediaType.APPLICATION_JSON)
            .body(BodyInserters.fromValue(payload))
            .retrieve()
            .bodyToMono(Map::class.java)
            .onErrorResume { e -> Mono.just(mapOf("error" to (e.message ?: "unknown error"))) }
            .block() ?: emptyMap<String, Any>()
    }

    fun askStream(projectId: String, question: String, traceId: String): Flux<StreamEvent> {
        val payload = buildPayload(projectId, question, traceId)
        val typeRef = object : ParameterizedTypeReference<StreamEvent>() {}
        return client.post().uri("/api/ask/stream")
            .contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.TEXT_EVENT_STREAM)
            .body(BodyInserters.fromValue(payload))
            .retrieve()
            .bodyToFlux(typeRef)
    }

    private fun buildPayload(projectId: String, question: String, traceId: String): AskPayload =
        AskPayload(
            projectId = projectId,
            question = question,
            context = AskContext(implVersion = "impl@dev", coreVersion = "core@dev"),
            flags = AskFlags(includePatches = true, includeVerifySteps = true),
            traceId = traceId
        )
}

data class AskPayload(
    val projectId: String,
    val question: String,
    val context: AskContext,
    val flags: AskFlags,
    val traceId: String
)

data class AskContext(
    val implVersion: String,
    val coreVersion: String
)

data class AskFlags(
    val includePatches: Boolean,
    val includeVerifySteps: Boolean
)

data class StreamEvent(
    val type: String,
    val data: Map<String, Any?> = emptyMap()
)
