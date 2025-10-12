package com.ritense.docy.agentcore.repository

import com.ritense.docy.agentcore.domain.Project
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface ProjectRepository : JpaRepository<Project, UUID> {
    fun existsByName(name: String): Boolean
    fun existsBySlug(slug: String): Boolean
    fun findByName(name: String): Project?
}
