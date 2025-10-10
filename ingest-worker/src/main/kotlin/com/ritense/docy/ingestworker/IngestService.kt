package com.ritense.docy.ingestworker

import com.ritense.docy.ingestworker.bridge.BridgeBuilder
import com.ritense.docy.ingestworker.db.IngestRunDao
import com.ritense.docy.ingestworker.db.RegistryDao
import com.ritense.docy.ingestworker.db.SnippetDao
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.nio.file.Files
import java.nio.file.Path
import java.util.*
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.relativeTo
import kotlin.streams.asSequence

@Service
class IngestService(
    private val registryDao: RegistryDao,
    private val snippetDao: SnippetDao,
    private val ingestRunDao: IngestRunDao,
    private val embedder: Embedder,
    private val bridgeBuilder: BridgeBuilder
) {

    private val logger = LoggerFactory.getLogger(IngestService::class.java)

    fun ingest(config: IngestConfig) {
        val startTime = System.currentTimeMillis()
        val workingDir = config.dir ?: throw IllegalArgumentException("Directory must be provided")

        logger.info("Ingest start: project=${config.project} repoKind=${config.repoKind} version=${config.version} dir=$workingDir")

        // Ensure registry entries exist
        val ids = registryDao.ensureProjectRepoVersion(config.project, config.repoKind, config.version)

        // Start ingest run
        val runId = ingestRunDao.start(ids.projectId, ids.repoId, ids.versionId, "CLI ingest")

        try {
            // Delete existing snippets for this version
            val deletedCount = snippetDao.deleteBy(ids.projectId, ids.repoId, ids.versionId)
            logger.info("Deleted $deletedCount existing snippets")

            // Scan files
            val files = scanFiles(workingDir, config.include, config.exts)
            logger.info("Found ${files.size} files to index")

            var totalChunks = 0
            var totalEmbedded = 0

            // Process each file
            files.forEach { file ->
                try {
                    val relativePath = file.relativeTo(workingDir).toString()
                    val content = file.readText()
                    val lang = file.extension

                    // Simple chunking
                    val chunks = chunkContent(content, config.maxLines, config.overlap)
                    totalChunks += chunks.size

                    // Embed and store each chunk
                    chunks.forEachIndexed { index, chunk ->
                        val embedding = embedder.embed(chunk)
                        snippetDao.insertSnippet(
                            projectId = ids.projectId,
                            repoId = ids.repoId,
                            versionId = ids.versionId,
                            repoKind = config.repoKind,
                            path = relativePath,
                            lang = lang,
                            module = null,
                            symbol = null,
                            signature = null,
                            visibility = null,
                            lineStart = index * (config.maxLines - config.overlap),
                            lineEnd = index * (config.maxLines - config.overlap) + chunk.lines().size,
                            doc = null,
                            code = chunk,
                            imports = emptyList(),
                            metadata = "{}",
                            embedding = embedding
                        )
                        totalEmbedded++
                    }

                    logger.debug("Indexed $relativePath: ${chunks.size} chunks")
                } catch (e: Exception) {
                    logger.error("Failed to process file $file", e)
                }
            }

            // Build cross-repo bridges if core repository is specified
            var bridgeCount = 0
            if (config.buildBridges && config.coreDir != null) {
                logger.info("Building cross-repo bridges...")

                // Get or create core repo/version entries
                val coreIds = registryDao.ensureProjectRepoVersion(
                    config.project,
                    "core",
                    config.coreVersion ?: "core@latest"
                )

                bridgeCount = bridgeBuilder.buildBridges(
                    projectId = ids.projectId,
                    implRepoId = ids.repoId,
                    implVersionId = ids.versionId,
                    coreRepoId = coreIds.repoId,
                    coreVersionId = coreIds.versionId,
                    implRepoPath = workingDir,
                    coreRepoPath = config.coreDir
                )

                logger.info("Built $bridgeCount cross-repo bridges")
            }

            // Update stats and mark run as successful
            ingestRunDao.updateStats(runId, files.size, totalChunks, totalEmbedded)
            ingestRunDao.finish(runId, true)

            val duration = System.currentTimeMillis() - startTime
            logger.info("Ingest done: files=${files.size}, chunks=$totalChunks, embedded=$totalEmbedded, bridges=$bridgeCount, time=${duration} ms")

        } catch (e: Exception) {
            ingestRunDao.finish(runId, false)
            throw e
        }
    }

    private fun scanFiles(baseDir: Path, includeDirs: List<String>, extensions: List<String>): List<Path> {
        val files = mutableListOf<Path>()

        includeDirs.forEach { includeDir ->
            val searchDir = baseDir.resolve(includeDir)
            if (Files.exists(searchDir) && Files.isDirectory(searchDir)) {
                Files.walk(searchDir)
                    .asSequence()
                    .filter { it.isRegularFile() }
                    .filter { extensions.contains(it.extension) }
                    .forEach { files.add(it) }
            }
        }

        return files
    }

    private fun chunkContent(content: String, maxLines: Int, overlap: Int): List<String> {
        val lines = content.lines()
        val chunks = mutableListOf<String>()

        var i = 0
        while (i < lines.size) {
            val end = minOf(i + maxLines, lines.size)
            val chunk = lines.subList(i, end).joinToString("\n")
            chunks.add(chunk)

            // Move forward with overlap
            i += maxLines - overlap
            if (i >= lines.size) break
        }

        return chunks
    }
}

@Service
class Embedder {
    // Placeholder - will be implemented with Spring AI Mistral integration
    fun embed(text: String): FloatArray {
        // TODO: Integrate with Mistral embeddings API
        return FloatArray(1024) { 0.0f }
    }
}
