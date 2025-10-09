package com.ritense.docy.agentcore

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.springframework.ai.embedding.EmbeddingModel
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest

@SpringBootTest
class MistralEmbeddingTest {

    @Autowired
    lateinit var embeddingModel: EmbeddingModel

    @Test
    fun `test Mistral embedding generation`() {
        val text = "This is a test sentence for embedding"

        val result = embeddingModel.embed(text)

        assertNotNull(result, "Embedding should not be null")
        assertEquals(1024, result.size, "Mistral embeddings should be 1024 dimensions")
        assertTrue(result.all { it.isFinite() }, "All embedding values should be finite")
    }

    @Test
    fun `test batch embedding generation`() {
        val texts = listOf(
            "First test sentence",
            "Second test sentence"
        )

        val results = embeddingModel.embed(texts)

        assertNotNull(results, "Results should not be null")
        assertEquals(2, results.size, "Should have 2 embeddings")
        results.forEach { embedding ->
            assertEquals(1024, embedding.size, "Each embedding should be 1024 dimensions")
        }
    }
}
