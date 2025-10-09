package com.ritense.docy.ingestworker.git

import org.eclipse.jgit.api.Git
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.nio.file.Files
import java.nio.file.Path

@Component
class GitCloner {

    private val logger = LoggerFactory.getLogger(GitCloner::class.java)

    /**
     * Clones a Git repository to a temporary directory
     * @param gitUrl The Git repository URL
     * @param branch Optional branch to checkout (defaults to HEAD)
     * @param username Optional username for authentication
     * @param password Optional password/token for authentication
     * @return Path to the cloned repository
     */
    fun clone(
        gitUrl: String,
        branch: String? = null,
        username: String? = null,
        password: String? = null
    ): CloneResult {
        val tempDir = Files.createTempDirectory("docy-clone-")
        logger.info("Cloning repository from $gitUrl to $tempDir")

        try {
            val cloneCommand = Git.cloneRepository()
                .setURI(gitUrl)
                .setDirectory(tempDir.toFile())

            // Set branch if specified
            branch?.let { cloneCommand.setBranch(it) }

            // Set credentials if provided
            if (username != null && password != null) {
                cloneCommand.setCredentialsProvider(
                    UsernamePasswordCredentialsProvider(username, password)
                )
            }

            val git = cloneCommand.call()
            val headRef = git.repository.resolve("HEAD")
            val commitId = headRef?.name ?: "unknown"

            git.close()

            logger.info("Successfully cloned repository to $tempDir (commit: $commitId)")
            return CloneResult(tempDir, commitId)

        } catch (e: Exception) {
            // Clean up on failure
            tempDir.toFile().deleteRecursively()
            logger.error("Failed to clone repository from $gitUrl", e)
            throw GitCloneException("Failed to clone repository: ${e.message}", e)
        }
    }

    /**
     * Cleans up a cloned repository directory
     */
    fun cleanup(path: Path) {
        try {
            logger.info("Cleaning up cloned repository at $path")
            path.toFile().deleteRecursively()
        } catch (e: Exception) {
            logger.warn("Failed to clean up directory $path", e)
        }
    }
}

data class CloneResult(
    val path: Path,
    val commitId: String
)

class GitCloneException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
