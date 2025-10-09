package com.ritense.docy.ingestworker

import com.ritense.docy.ingestworker.git.GitCloner
import org.slf4j.LoggerFactory
import org.springframework.boot.CommandLineRunner
import org.springframework.stereotype.Component
import java.nio.file.Path
import kotlin.io.path.Path

@Component
class IngestRunner(
    private val ingestService: IngestService,
    private val gitCloner: GitCloner
) : CommandLineRunner {

    private val logger = LoggerFactory.getLogger(IngestRunner::class.java)

    override fun run(vararg args: String) {
        val parsedArgs = parseArguments(args.toList())

        if (parsedArgs.isEmpty()) {
            logger.info("No arguments provided. Skipping ingest.")
            return
        }

        val config = IngestConfig.fromMap(parsedArgs)
        logger.info("Starting ingest with config: $config")

        var tempCloneDir: Path? = null
        try {
            val workingDir = if (config.gitUrl != null) {
                // Clone repository
                val cloneResult = gitCloner.clone(
                    gitUrl = config.gitUrl,
                    branch = config.branch,
                    username = config.gitUsername,
                    password = config.gitPassword
                )
                tempCloneDir = cloneResult.path
                logger.info("Cloned repository (commit: ${cloneResult.commitId}) to ${cloneResult.path}")
                cloneResult.path
            } else {
                // Use provided directory
                config.dir ?: throw IllegalArgumentException("Either --gitUrl or --dir must be provided")
            }

            ingestService.ingest(config.copy(dir = workingDir))

        } catch (e: Exception) {
            logger.error("Ingest failed: ${e.message}", e)
            throw e
        } finally {
            // Clean up cloned repository if it exists
            tempCloneDir?.let { gitCloner.cleanup(it) }
        }
    }

    private fun parseArguments(args: List<String>): Map<String, String> {
        return args.filter { it.startsWith("--") }
            .mapNotNull { arg ->
                val parts = arg.removePrefix("--").split("=", limit = 2)
                if (parts.size == 2) parts[0] to parts[1] else null
            }
            .toMap()
    }
}

data class IngestConfig(
    val project: String,
    val repoKind: String,
    val version: String,
    val dir: Path?,
    val gitUrl: String?,
    val branch: String?,
    val gitUsername: String?,
    val gitPassword: String?,
    val include: List<String>,
    val exts: List<String>,
    val maxLines: Int,
    val overlap: Int
) {
    companion object {
        fun fromMap(args: Map<String, String>): IngestConfig {
            return IngestConfig(
                project = args["project"] ?: throw IllegalArgumentException("--project is required"),
                repoKind = args["repoKind"] ?: "implementation",
                version = args["version"] ?: throw IllegalArgumentException("--version is required"),
                dir = args["dir"]?.let { Path(it) },
                gitUrl = args["gitUrl"],
                branch = args["branch"],
                gitUsername = args["gitUsername"],
                gitPassword = args["gitPassword"],
                include = args["include"]?.split(",") ?: listOf("src"),
                exts = args["exts"]?.split(",") ?: listOf("kt", "java", "md"),
                maxLines = args["maxLines"]?.toIntOrNull() ?: 200,
                overlap = args["overlap"]?.toIntOrNull() ?: 20
            )
        }
    }
}
