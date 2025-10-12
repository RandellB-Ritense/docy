package com.ritense.docy.agentcore.repository

import com.ritense.docy.agentcore.domain.Workspace
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface WorkspaceRepository : JpaRepository<Workspace, UUID> {
    fun findFirstByOrderByCreatedAtAsc(): Workspace?
}
