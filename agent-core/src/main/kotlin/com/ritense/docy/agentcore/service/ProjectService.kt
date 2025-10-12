package com.ritense.docy.agentcore.service

import com.ritense.docy.agentcore.api.ProjectSummary
import com.ritense.docy.agentcore.domain.Project
import com.ritense.docy.agentcore.domain.Workspace
import com.ritense.docy.agentcore.repository.ProjectRepository
import com.ritense.docy.agentcore.repository.WorkspaceRepository
import jakarta.annotation.PostConstruct
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Service
@Transactional
class ProjectService(
    private val projectRepository: ProjectRepository,
    private val workspaceRepository: WorkspaceRepository
) {
    private var defaultWorkspaceId: UUID? = null

    @PostConstruct
    fun init() {
        // Get or create default workspace
        val workspace = workspaceRepository.findFirstByOrderByCreatedAtAsc()
            ?: workspaceRepository.save(Workspace(name = "Default Workspace"))
        defaultWorkspaceId = workspace.id
    }

    fun getAllProjects(): List<ProjectSummary> {
        return projectRepository.findAll().map { p ->
            ProjectSummary(id = p.id!!, name = p.name, slug = p.slug)
        }
    }

    fun addProject(name: String): Project {
        if (name.isBlank()) {
            throw IllegalArgumentException("Project name cannot be empty")
        }
        
        val trimmedName = name.trim()
        
        if (projectRepository.existsByName(trimmedName)) {
            throw IllegalArgumentException("Project already exists")
        }

        val slug = generateSlug(trimmedName)
        
        val project = Project(
            workspaceId = defaultWorkspaceId!!,
            name = trimmedName,
            slug = slug,
            visibility = "private"
        )
        
        return projectRepository.save(project)
    }

    fun deleteProject(id: UUID) {

        projectRepository.deleteById(id)
    }

    private fun generateSlug(name: String): String {
        var baseSlug = name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        
        var slug = baseSlug
        var counter = 1
        
        while (projectRepository.existsBySlug(slug)) {
            slug = "$baseSlug-$counter"
            counter++
        }
        
        return slug
    }
}
