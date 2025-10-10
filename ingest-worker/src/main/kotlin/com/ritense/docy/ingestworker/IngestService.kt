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

    // tune these to your liking
    private val logEveryFiles = 5          // INFO every 5 files
    private val logEveryChunks = 50        // INFO every 50 chunks
    private val debugEachChunk = false     // flip to true when deep-debugging

    fun ingest(config: IngestConfig) {
        val t0 = System.currentTimeMillis()
        val workingDir = config.dir ?: throw IllegalArgumentException("Directory must be provided")

        logger.info("INGEST ▶ start project={} repoKind={} version={} dir={}",
            config.project, config.repoKind, config.version, workingDir)

        val ids = registryDao.ensureProjectRepoVersion(config.project, config.repoKind, config.version)
        val runId = ingestRunDao.start(ids.projectId, ids.repoId, ids.versionId, "CLI ingest")

        try {
            // Phase: cleanup
            val tCleanup0 = System.currentTimeMillis()
            val deletedCount = snippetDao.deleteBy(ids.projectId, ids.repoId, ids.versionId)
            logger.info("CLEANUP ✓ removed {} existing snippets ({} ms)",
                deletedCount, System.currentTimeMillis() - tCleanup0)

            // Phase: scan
            val tScan0 = System.currentTimeMillis()
            val files = scanFiles(workingDir, config.include, config.exts)
            logger.info("SCAN ✓ found {} files in {} ms (include={}, exts={})",
                files.size, System.currentTimeMillis() - tScan0, config.include, config.exts)

            var totalChunks = 0
            var totalEmbedded = 0

            // Phase: per-file processing
            files.forEachIndexed { idx, file ->
                val i = idx + 1
                val fileStart = System.currentTimeMillis()

                val relativePath = try { file.relativeTo(workingDir).toString() } catch (_: Exception) { file.toString() }
                if (i == 1 || i % logEveryFiles == 0 || i == files.size) {
                    logger.info("FILE ▶ [{}/{}] {}", i, files.size, relativePath)
                } else {
                    logger.debug("FILE ▶ [{}/{}] {}", i, files.size, relativePath)
                }

                try {
                    val content = file.readText()
                    val lang = file.extension

                    // chunk
                    val tChunk0 = System.currentTimeMillis()
                    val chunks = chunkContent(content, config.maxLines, config.overlap)
                    val chunkDur = System.currentTimeMillis() - tChunk0
                    totalChunks += chunks.size
                    logger.debug("CHUNK ✓ {} chunks in {} ms ({})", chunks.size, chunkDur, relativePath)

                    // embed + insert
                    var embeddedThisFile = 0
                    val tEmbed0 = System.currentTimeMillis()
                    chunks.forEachIndexed { cidx, chunk ->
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
                            lineStart = cidx * (config.maxLines - config.overlap),
                            lineEnd = cidx * (config.maxLines - config.overlap) + chunk.lines().size,
                            doc = null,
                            code = chunk,
                            imports = emptyList(),
                            metadata = "{}",
                            embedding = embedding
                        )
                        embeddedThisFile++
                        totalEmbedded++

                        if (debugEachChunk) {
                            logger.debug("EMBED ▷ {}/{} chunk for {}", cidx + 1, chunks.size, relativePath)
                        } else if ((totalEmbedded % logEveryChunks) == 0) {
                            logger.info("EMBED ✓ totalEmbedded={}", totalEmbedded)
                        }
                    }
                    val embedDur = System.currentTimeMillis() - tEmbed0

                    val fileDur = System.currentTimeMillis() - fileStart
                    logger.debug("FILE ✓ [{}] chunks={} embedded={} time={} ms (chunk={} ms, embed={} ms)",
                        relativePath, chunks.size, embeddedThisFile, fileDur, chunkDur, embedDur)

                } catch (e: Exception) {
                    logger.error("FILE ✗ [{}] failed: {}", relativePath, e.message, e)
                }
            }

            // Phase: bridges
            var bridgeCount = 0
            if (config.buildBridges && config.coreDir != null) {
                val tBridge0 = System.currentTimeMillis()
                logger.info("BRIDGE ▶ building cross-repo bridges…")
                val coreIds = registryDao.ensureProjectRepoVersion(
                    config.project, "core", config.coreVersion ?: "core@latest"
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
                logger.info("BRIDGE ✓ built {} in {} ms",
                    bridgeCount, System.currentTimeMillis() - tBridge0)
            }

            // stats + finish
            ingestRunDao.updateStats(runId, files.size, totalChunks, totalEmbedded)
            ingestRunDao.finish(runId, true)

            logger.info(
                "INGEST ✓ done files={} chunks={} embedded={} bridges={} time={} ms",
                files.size, totalChunks, totalEmbedded, bridgeCount, System.currentTimeMillis() - t0
            )

        } catch (e: Exception) {
            ingestRunDao.finish(runId, false)
            logger.error("INGEST ✗ failed: {}", e.message, e)
            throw e
        }
    }

    private fun scanFiles(baseDir: Path, includeDirs: List<String>, extensions: List<String>): List<Path> {
        val wanted = extensions.map { it.lowercase() }.toSet()
        val files = mutableListOf<Path>()

        includeDirs.ifEmpty { listOf(".") }.forEach { includeDir ->
            val searchDir = if (includeDir == "." || includeDir.isBlank()) baseDir else baseDir.resolve(includeDir)
            if (!Files.exists(searchDir)) {
                logger.info("SCAN ▶ skip (missing): {}", searchDir)
                return@forEach
            }
            if (!Files.isDirectory(searchDir)) {
                logger.info("SCAN ▶ skip (not a dir): {}", searchDir)
                return@forEach
            }

            val before = files.size
            Files.walk(searchDir).asSequence()
                .filter { it.isRegularFile() }
                .filter { wanted.contains(it.extension.lowercase()) }
                .forEach { files.add(it) }

            logger.info("SCAN ▶ {} -> +{} matches (exts={})",
                searchDir, files.size - before, wanted)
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
