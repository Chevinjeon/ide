package com.github.firebender.androidstudiocopilot

import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity

class ProjectStartupActivity : ProjectActivity {
    private val log = logger<ProjectStartupActivity>()
    
    override suspend fun execute(project: Project) {
        log.info("Project Startup Activity executed for project: ${project.name}")
        try {
            val service = project.service<ComposePreviewService>()
            log.info("ComposePreviewService initialized successfully")
        } catch (e: Exception) {
            log.error("Failed to initialize services: ${e.message}", e)
        }
    }
}
