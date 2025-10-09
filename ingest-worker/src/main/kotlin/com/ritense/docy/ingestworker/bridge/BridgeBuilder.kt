package com.ritense.docy.ingestworker.bridge

import com.ritense.docy.ingestworker.db.Bridge
import com.ritense.docy.ingestworker.db.BridgeDao
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.nio.file.Path
import java.util.*

@Service
class BridgeBuilder(
    private val bridgeDao: BridgeDao
) {
    private val logger = LoggerFactory.getLogger(BridgeBuilder::class.java)

    /**
     * Analyzes implementation repository code to find cross-repo relations
     * @param projectId The project ID
     * @param implRepoId Implementation repository ID
     * @param implVersionId Implementation version ID
     * @param coreRepoId Core repository ID (if applicable)
     * @param coreVersionId Core version ID (if applicable)
     * @param implRepoPath Path to implementation repository
     * @param coreRepoPath Path to core repository (optional)
     * @return Number of bridges created
     */
    fun buildBridges(
        projectId: UUID,
        implRepoId: UUID,
        implVersionId: UUID,
        coreRepoId: UUID?,
        coreVersionId: UUID?,
        implRepoPath: Path,
        coreRepoPath: Path? = null
    ): Int {
        logger.info("Building bridges for implementation repo at $implRepoPath")

        // Clear existing bridges for this version
        val deleted = bridgeDao.deleteBridgesByVersion(projectId, implVersionId)
        logger.info("Deleted $deleted existing bridges")

        if (coreRepoId == null || coreVersionId == null || coreRepoPath == null) {
            logger.info("No core repository specified, skipping bridge building")
            return 0
        }

        var bridgeCount = 0

        // Find import statements and analyze dependencies
        val implFiles = findSourceFiles(implRepoPath)
        val coreFiles = findSourceFiles(coreRepoPath)

        // Build maps of symbols from core repo
        val coreSymbols = extractSymbols(coreFiles)

        // Analyze implementation files for references to core symbols
        for (implFile in implFiles) {
            val relations = findRelations(implFile, coreSymbols, implRepoPath, coreRepoPath)

            for (relation in relations) {
                try {
                    bridgeDao.insertBridge(
                        Bridge(
                            projectId = projectId,
                            implRepoId = implRepoId,
                            coreRepoId = coreRepoId,
                            implVersionId = implVersionId,
                            coreVersionId = coreVersionId,
                            implSymbol = relation.implSymbol,
                            implPath = relation.implPath,
                            coreSymbol = relation.coreSymbol,
                            corePath = relation.corePath,
                            relation = relation.type,
                            evidence = relation.evidence
                        )
                    )
                    bridgeCount++
                } catch (e: Exception) {
                    logger.warn("Failed to insert bridge for ${relation.implSymbol} -> ${relation.coreSymbol}", e)
                }
            }
        }

        logger.info("Created $bridgeCount bridges")
        return bridgeCount
    }

    private fun findSourceFiles(repoPath: Path): List<Path> {
        return repoPath.toFile()
            .walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "java", "ts", "js") }
            .map { it.toPath() }
            .toList()
    }

    private fun extractSymbols(files: List<Path>): Map<String, SymbolInfo> {
        val symbols = mutableMapOf<String, SymbolInfo>()

        for (file in files) {
            try {
                val content = file.toFile().readText()
                val fileSymbols = parseSymbols(content, file)
                symbols.putAll(fileSymbols)
            } catch (e: Exception) {
                logger.warn("Failed to extract symbols from $file", e)
            }
        }

        return symbols
    }

    private fun parseSymbols(content: String, file: Path): Map<String, SymbolInfo> {
        val symbols = mutableMapOf<String, SymbolInfo>()

        // Simple regex-based parsing for common patterns
        // class/interface declarations
        val classPattern = Regex("""(?:class|interface|object|enum)\s+(\w+)""")
        classPattern.findAll(content).forEach { match ->
            val name = match.groupValues[1]
            symbols[name] = SymbolInfo(name, file, "class")
        }

        // function/method declarations
        val functionPattern = Regex("""(?:fun|function)\s+(\w+)""")
        functionPattern.findAll(content).forEach { match ->
            val name = match.groupValues[1]
            symbols[name] = SymbolInfo(name, file, "function")
        }

        return symbols
    }

    private fun findRelations(
        implFile: Path,
        coreSymbols: Map<String, SymbolInfo>,
        implRepoPath: Path,
        coreRepoPath: Path
    ): List<Relation> {
        val relations = mutableListOf<Relation>()

        try {
            val content = implFile.toFile().readText()
            val implPath = implRepoPath.relativize(implFile).toString()

            // Look for imports and references to core symbols
            for ((symbolName, symbolInfo) in coreSymbols) {
                if (content.contains(symbolName)) {
                    val corePath = coreRepoPath.relativize(symbolInfo.path).toString()

                    // Determine relation type based on context
                    val relationType = when {
                        content.contains("import.*$symbolName".toRegex()) -> "calls"
                        content.contains("extends\\s+$symbolName".toRegex()) -> "extends"
                        content.contains("implements\\s+$symbolName".toRegex()) -> "implements"
                        else -> "calls"
                    }

                    relations.add(
                        Relation(
                            implSymbol = extractImplSymbol(content, symbolName),
                            implPath = implPath,
                            coreSymbol = symbolName,
                            corePath = corePath,
                            type = relationType,
                            evidence = """{"reference":"$symbolName","context":"${content.substring(maxOf(0, content.indexOf(symbolName) - 50), minOf(content.length, content.indexOf(symbolName) + 50))}"}"""
                        )
                    )
                }
            }
        } catch (e: Exception) {
            logger.warn("Failed to find relations in $implFile", e)
        }

        return relations
    }

    private fun extractImplSymbol(content: String, referencedSymbol: String): String {
        // Try to find the class/function that uses the referenced symbol
        val classPattern = Regex("""class\s+(\w+)[^{]*\{[^}]*$referencedSymbol""")
        val match = classPattern.find(content)
        return match?.groupValues?.get(1) ?: "unknown"
    }
}

data class SymbolInfo(
    val name: String,
    val path: Path,
    val type: String
)

data class Relation(
    val implSymbol: String,
    val implPath: String,
    val coreSymbol: String,
    val corePath: String,
    val type: String,
    val evidence: String?
)
