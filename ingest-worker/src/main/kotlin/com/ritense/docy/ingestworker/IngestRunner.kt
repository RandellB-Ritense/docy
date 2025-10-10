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

        var tempImplCloneDir: Path? = null
        var tempCoreCloneDir: Path? = null

        try {
            // Clone or resolve implementation repository
            val implWorkingDir = if (config.gitUrl != null) {
                val cloneResult = gitCloner.clone(
                    gitUrl = config.gitUrl,
                    branch = config.branch,
                    username = config.gitUsername,
                    password = config.gitPassword
                )
                tempImplCloneDir = cloneResult.path
                logger.info("Cloned implementation repo (commit: ${cloneResult.commitId}) to ${cloneResult.path}")
                cloneResult.path
            } else {
                config.dir ?: throw IllegalArgumentException("Either --gitUrl or --dir must be provided")
            }

            // Clone or resolve core repository if specified
            val coreWorkingDir = if (config.coreGitUrl != null) {
                val cloneResult = gitCloner.clone(
                    gitUrl = config.coreGitUrl,
                    branch = config.coreBranch,
                    username = config.gitUsername,
                    password = config.gitPassword
                )
                tempCoreCloneDir = cloneResult.path
                logger.info("Cloned core repo (commit: ${cloneResult.commitId}) to ${cloneResult.path}")
                cloneResult.path
            } else {
                config.coreDir
            }

            ingestService.ingest(config.copy(dir = implWorkingDir, coreDir = coreWorkingDir))

        } catch (e: Exception) {
            logger.error("Ingest failed: ${e.message}", e)
            throw e
        } finally {
            // Clean up cloned repositories
            tempImplCloneDir?.let { gitCloner.cleanup(it) }
            tempCoreCloneDir?.let { gitCloner.cleanup(it) }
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
    val coreDir: Path?,
    val coreGitUrl: String?,
    val coreBranch: String?,
    val coreVersion: String?,
    val include: List<String>,
    val exts: List<String>,
    val maxLines: Int,
    val overlap: Int,
    val buildBridges: Boolean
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
                coreDir = args["coreDir"]?.let { Path(it) },
                coreGitUrl = args["coreGitUrl"],
                coreBranch = args["coreBranch"],
                coreVersion = args["coreVersion"],
                include = args["include"]?.split(",") ?: listOf("src"),
                exts = args["exts"]?.split(",") ?: listOf("kt", "java", "md"),
                maxLines = args["maxLines"]?.toIntOrNull() ?: 200,
                overlap = args["overlap"]?.toIntOrNull() ?: 20,
                buildBridges = args["buildBridges"]?.toBoolean() ?: true
            )
        }
    }
}
