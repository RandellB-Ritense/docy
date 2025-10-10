package com.ritense.docy.ingestworker

import org.slf4j.LoggerFactory
import org.springframework.ai.embedding.EmbeddingModel
import org.springframework.stereotype.Service

@Service
class Embedder(private val embeddingModel: EmbeddingModel) {

    private val log = LoggerFactory.getLogger(javaClass)

    /** Single text -> List<Float> (fits DAO param typed as List<*>) */
    fun embed(text: String): List<Float> {
        return try {
            val resp = embeddingModel.embedForResponse(listOf(text))
            val outAny: Any = resp.results.first().output   // property access in Kotlin
            toFloatList(outAny)
        } catch (e: Exception) {
            log.error("Embedding failed: ${e.message}", e)
            zeroList(DEFAULT_DIM)
        }
    }

    /** Batch: List<List<Float>> */
    fun embedBatch(texts: List<String>): List<List<Float>> {
        if (texts.isEmpty()) return emptyList()
        return try {
            val resp = embeddingModel.embedForResponse(texts)
            resp.results.map { r -> toFloatList(r.output as Any) }
        } catch (e: Exception) {
            log.error("Batch embedding failed: ${e.message}", e)
            texts.map { zeroList(DEFAULT_DIM) }
        }
    }

    /** Robust converter for Spring AI output (List<Number> | FloatArray | DoubleArray | …) -> List<Float> */
    private fun toFloatList(out: Any): List<Float> = when (out) {
        is List<*> -> out.filterIsInstance<Number>().map { it.toFloat() }
        is FloatArray -> out.toList()
        is DoubleArray -> out.map { it.toFloat() }
        is Array<*> -> out.filterIsInstance<Number>().map { it.toFloat() }
        else -> {
            log.warn("Unexpected embedding output type: {}", out::class.java.name)
            zeroList(DEFAULT_DIM)
        }
    }

    private fun zeroList(dim: Int) = List(dim) { 0f }

    companion object {
        // If you know your model dim, set it here. Mistral-embed is typically 1024.
        private const val DEFAULT_DIM = 1024
    }
}