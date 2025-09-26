package com.ritense.docy.ui

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.BodyInserters
import org.springframework.web.reactive.function.client.WebClient
import reactor.core.publisher.Mono
import java.util.*

@Configuration
class WebClientConfig(@Value("\${agentcore.base-url}") private val baseUrl: String) {
    @Bean fun agentCoreWebClient(): WebClient = WebClient.builder().baseUrl(baseUrl).build()
}

@Component
class AgentCoreClient(private val client: WebClient) {
    fun ask(projectId: String, question: String): Map<*, *> {
        val payload = mapOf(
            "projectId" to projectId,
            "question" to question,
            "context" to mapOf("implVersion" to "impl@dev", "coreVersion" to "core@dev"),
            "flags" to mapOf("includePatches" to true, "includeVerifySteps" to true),
            "traceId" to UUID.randomUUID().toString()
        )
        return client.post().uri("/api/ask")
            .contentType(MediaType.APPLICATION_JSON)
            .body(BodyInserters.fromValue(payload))
            .retrieve()
            .bodyToMono(Map::class.java)
            .onErrorResume { e -> Mono.just(mapOf("error" to (e.message ?: "unknown error"))) }
            .block() ?: emptyMap<String, Any>()
    }
}