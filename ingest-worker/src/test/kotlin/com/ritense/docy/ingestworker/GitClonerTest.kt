package com.ritense.docy.ingestworker

import com.ritense.docy.ingestworker.git.GitCloner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.nio.file.Files

@SpringBootTest
class GitClonerTest {

    @Autowired
    lateinit var gitCloner: GitCloner

    @Test
    fun `test clone public repository`() {
        // Using a small public repository for testing
        val gitUrl = "https://github.com/octocat/Hello-World.git"

        val result = gitCloner.clone(gitUrl)

        try {
            assertNotNull(result.path, "Clone path should not be null")
            assertTrue(Files.exists(result.path), "Cloned directory should exist")
            assertTrue(Files.isDirectory(result.path), "Cloned path should be a directory")
            assertTrue(Files.exists(result.path.resolve(".git")), ".git directory should exist")
            assertNotNull(result.commitId, "Commit ID should not be null")
            assertTrue(result.commitId.isNotEmpty(), "Commit ID should not be empty")
        } finally {
            gitCloner.cleanup(result.path)
        }
    }
}
