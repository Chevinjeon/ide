package com.github.firebender.androidstudiocopilot.actions

import com.github.firebender.androidstudiocopilot.ComposePreviewCapture
import com.github.firebender.androidstudiocopilot.ComposePreviewService
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Action to capture Compose Preview images and send to AI agent
 */
class CapturePreviewAction : AnAction("Capture Compose Preview") {
    private val log = logger<CapturePreviewAction>()
    
    companion object {
        // Get notification group for preview capture notifications (registered in plugin.xml)
        private fun getNotificationGroup(): com.intellij.notification.NotificationGroup {
            return NotificationGroupManager.getInstance()
                .getNotificationGroup("ComposePreviewCapture")
                ?: throw IllegalStateException("ComposePreviewCapture notification group not registered in plugin.xml")
        }
    }
    
    /**
     * Show a notification in the IDE UI.
     */
    private fun showNotification(project: Project, title: String, content: String, type: NotificationType = NotificationType.INFORMATION) {
        com.intellij.openapi.application.ApplicationManager.getApplication().invokeLater {
            val notificationGroup = getNotificationGroup()
            val notification = notificationGroup.createNotification(title, content, type)
            notification.notify(project)
        }
    }

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        
        // For Tools menu and keyboard shortcuts, we need to find the file ourselves
        // Priority: 1) Currently open file, 2) Project view selection
        
        var psiFile: com.intellij.psi.PsiFile? = null
        val psiManager = com.intellij.psi.PsiManager.getInstance(project)
        
        // Strategy 1: Get from currently open file in editor (most common for keyboard shortcuts)
        val fileEditorManager = FileEditorManager.getInstance(project)
        val openFile = fileEditorManager.selectedFiles.firstOrNull()
        if (openFile?.name?.endsWith(".kt") == true) {
            psiFile = psiManager.findFile(openFile)
            log.info("Using open file: ${openFile.name}")
        }
        
        // Strategy 2: Get from Project view selection (for when file is selected but not open)
        if (psiFile == null) {
            try {
                val projectView = com.intellij.ide.projectView.ProjectView.getInstance(project)
                val currentPane = projectView.currentProjectViewPane
                val tree = currentPane?.tree
                
                if (tree != null) {
                    val selectedPaths = tree.selectionPaths
                    if (selectedPaths != null && selectedPaths.isNotEmpty()) {
                        for (path in selectedPaths) {
                            val node = path.lastPathComponent
                            val userObject = (node as? javax.swing.tree.DefaultMutableTreeNode)?.userObject
                            
                            when (userObject) {
                                is com.intellij.openapi.vfs.VirtualFile -> {
                                    if (userObject.name.endsWith(".kt")) {
                                        psiFile = psiManager.findFile(userObject)
                                        log.info("Using Project view selection: ${userObject.name}")
                                        break
                                    }
                                }
                                is com.intellij.psi.PsiFile -> {
                                    val pf = userObject
                                    if (pf.name.endsWith(".kt")) {
                                        psiFile = pf
                                        log.info("Using Project view selection (PSI): ${pf.name}")
                                        break
                                    }
                                }
                                else -> {
                                    // Try to get VirtualFile from PSI element
                                    if (userObject is com.intellij.psi.PsiElement) {
                                        val vf = userObject.containingFile?.virtualFile
                                        if (vf != null && vf.name.endsWith(".kt")) {
                                            psiFile = psiManager.findFile(vf)
                                            log.info("Using Project view selection (from PsiElement): ${vf.name}")
                                            break
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (ex: Exception) {
                log.debug("Could not get file from Project view: ${ex.message}")
            }
        }
        
        // Store in immutable variable to avoid smart cast issues --> use a safe call
        val finalPsiFile: com.intellij.psi.PsiFile? = psiFile

        val service = project.service<ComposePreviewService>()
        val capture = ComposePreviewCapture(project)

        // Capture previews asynchronously (don't show progress message yet - wait to see if there are errors)
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Check if file is null first
                if (finalPsiFile == null) {
                    withContext(Dispatchers.Main) {
                        Messages.showWarningDialog(
                            project,
                            "No Kotlin file selected.\n\n" +
                                    "Please either:\n" +
                                    "1. Open a Kotlin file in the editor, or\n" +
                                    "2. Select a Kotlin file in Project view\n\n" +
                                    "Then use Tools menu or keyboard shortcut (Ctrl+Alt+P)",
                            "No File Selected"
                        )
                    }
                    return@launch
                }

                // Show progress indicator after validation
                withContext(Dispatchers.Main) {
                    showNotification(
                        project,
                        "Preview Capture",
                        "Capturing previews from ${finalPsiFile.name}...",
                        NotificationType.INFORMATION
                    )
                }

                // First check if previews exist in the file
                val previewsInFile = capture.findPreviewsInFile(finalPsiFile)
                
                if (previewsInFile.isEmpty()) {
                    // No previews found in the file
                    withContext(Dispatchers.Main) {
                        Messages.showInfoMessage(
                            project,
                            "No @Preview annotated composable functions found in ${finalPsiFile.name}\n\n" +
                                    "Make sure your composable function is annotated with @Preview.",
                            "No Previews Found"
                        )
                    }
                    return@launch
                }
                
                // Previews exist, try to capture them
                val previewData = capture.captureAllPreviews(finalPsiFile)

                withContext(Dispatchers.Main) {
                    if (previewData.isEmpty()) {
                        // Previews were found but couldn't be captured
                        // This could be because preview panel isn't open or scene managers aren't available
                        showNotification(
                            project,
                            "Preview Capture",
                            "Found ${previewsInFile.size} preview(s) in ${finalPsiFile.name}, but couldn't capture images.\n" +
                                    "The preview panel may need to be open, or the project may need to be built.",
                            NotificationType.WARNING
                        )
                    } else {
                        // Save images temporarily
                        val tempDir = File(System.getProperty("java.io.tmpdir"), "compose-previews")
                        tempDir.mkdirs()

                        previewData.forEachIndexed { index, data ->
                            val fileName = "${data.functionName}_${index}.png"
                            val filePath = File(tempDir, fileName).absolutePath
                            service.savePreviewImage(data.image, filePath)
                        }

                        // Send to AI agent for processing
                        service.sendPreviewsToAI(previewData)

                        Messages.showInfoMessage(
                            project,
                            "Captured ${previewData.size} preview(s) from ${finalPsiFile.name}\n" +
                                    "Images saved to: ${tempDir.absolutePath}\n",
                            "Previews Captured"
                        )

                        log.info("Successfully captured ${previewData.size} previews")
                    }
                }
            } catch (ex: Exception) {
                log.error("Failed to capture previews", ex)
                withContext(Dispatchers.Main) {
                    Messages.showErrorDialog(
                        project,
                        "Failed to capture previews: ${ex.message}",
                        "Capture Error"
                    )
                }
            }
        }
    }

    override fun update(e: AnActionEvent) {
        val project = e.project
        if (project == null) {
            e.presentation.isEnabledAndVisible = false
            return
        }
        
        // Always enable the action - let actionPerformed handle showing helpful messages
        // This allows users to click it from Tools menu even when no file is open/selected
        // They'll get clear instructions on what to do
        e.presentation.isVisible = true
        e.presentation.isEnabled = true
    }
} 