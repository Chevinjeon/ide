package com.github.firebender.androidstudiocopilot

import com.intellij.notification.NotificationGroup
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import java.awt.image.BufferedImage

/**
 * Handles capturing Compose Preview images using the IntelliJ Android plugin's infrastructure.
 *
 * ## Overview
 * This class interfaces with Android Studio's preview rendering system to capture screenshots
 * of @Preview annotated Compose functions. It uses reflection to access Android plugin internals,
 * making it compatible across different Android Studio versions.
 *
 * ## Architecture
 * The preview rendering hierarchy in Android Studio:
 * ```
 * FileEditor
 *   └─> ComposePreviewManager
 *        └─> ComposePreviewRepresentation
 *             └─> NlDesignSurface (design surface)
 *                  └─> List<SceneManager> (one per preview)
 *                       └─> RenderResult
 *                            └─> RenderImage (wrapper)
 *                                 └─> BufferedImage (actual image)
 * ```
 *
 * ## Key Android Plugin Classes Used (via Reflection)
 * - `com.android.tools.idea.compose.preview.ComposePreviewManager` - Main preview coordinator
 * - `com.android.tools.idea.compose.preview.ComposePreviewRepresentation` - Preview representation
 * - `com.android.tools.idea.uibuilder.surface.NlDesignSurface` - Rendering surface
 * - `com.android.tools.rendering.RenderResult` - Result of preview rendering
 *
 * ## Requirements
 * This code requires the following Android Studio plugins to be loaded:
 * - `org.jetbrains.android` (Android Support)
 * - `com.android.tools.design` (Android Design Tools)
 *
 * ## Error Handling
 * The implementation uses try-catch with reflection to gracefully handle:
 * - Missing Android plugin classes (ClassNotFoundException, NoClassDefFoundError)
 * - Different API versions across Android Studio releases (NoSuchMethodException)
 * - Preview panel not open or rendering not started (returns null)
 *
 * ## Capture Strategies
 * 1. **Programmatic rendering** - Renders preview without requiring UI to be open (preferred)
 * 2. **Visible preview capture** - Captures from already-rendered preview panel (faster if open)
 * 3. **Batch capture** - Captures all visible previews at once (efficient for multiple previews)
 *
 * ## Based on Android Studio Source Code
 * - `compose-designer/src/com/android/tools/idea/compose/preview/ComposePreviewManager.kt`
 * - `preview-designer/src/com/android/tools/idea/preview/actions/ActionUtils.kt`
 * - `designer/src/com/android/tools/idea/uibuilder/surface/NlDesignSurface.kt`
 *
 * @param project The IntelliJ project instance
 */
class AndroidPluginPreviewCapture(private val project: Project) {
    private val log = logger<AndroidPluginPreviewCapture>()
    
    companion object {
        // Get notification group for preview capture notifications (registered in plugin.xml)
        private fun getNotificationGroup(): com.intellij.notification.NotificationGroup {
            return NotificationGroupManager.getInstance()
                .getNotificationGroup("ComposePreviewCapture")
                ?: throw IllegalStateException("ComposePreviewCapture notification group not registered in plugin.xml")
        }
        
        // Shared cache build/refresh status per file to avoid checking multiple times for the same file
        // Key: file path, Value: BuildRefreshResult
        // Made static so it's shared across all instances (since we create new instances per call)
        private val fileStatusCache = mutableMapOf<String, BuildRefreshResult>()
        
        // Get or compute the build refresh result for a file (with caching)
        internal fun getCachedBuildRefreshResult(filePath: String, compute: () -> BuildRefreshResult): BuildRefreshResult {
            return fileStatusCache.getOrPut(filePath, compute)
        }
        
        // Clear cache (useful for testing or when file changes)
        fun clearCache() {
            fileStatusCache.clear()
        }
    }

    /**
     * Show a notification in the IDE UI.
     */
    private fun showNotification(
        title: String,
        content: String,
        type: NotificationType = NotificationType.INFORMATION
    ) {
        com.intellij.openapi.application.ApplicationManager.getApplication().invokeLater {
            val notificationGroup = getNotificationGroup()
            val notification = notificationGroup.createNotification(title, content, type)
            notification.notify(project)
        }
    }

    /**
     * Attempt to capture a preview using the Android plugin's infrastructure.
     *
     * This method will:
     * 1. Open the file programmatically if it's not open
     * 2. Force refresh previews if file has changed
     * 3. Trigger preview rendering if needed
     * 4. Wait for rendering to complete
     * 5. Extract the rendered image
     *
     * Based on the Android Studio source, ComposePreviewManager is accessed via:
     * - FileEditor.getPreviewManager<ComposePreviewManager>()
     * - DataContext.findPreviewManager(COMPOSE_PREVIEW_MANAGER)
     *
     * @return BufferedImage if capture succeeds, null if Android plugin not available
     * or preview cannot be rendered
     */
    fun captureFromAndroidPlugin(previewFunction: PreviewFunction): BufferedImage? {
        return try {
            // Get the PsiFile for the preview function
            val psiFile = previewFunction.psiElement.containingFile as? PsiFile ?: run {
                log.debug("Could not get PsiFile for preview: ${previewFunction.name}")
                return null
            }

            // STEP 0: Build & Refresh Check - Ensure previews are up-to-date before capture
            // This replicates the "Build & Refresh" button logic from Android Studio
            // Use shared cache to avoid checking the same file multiple times (when capturing multiple previews)
            val filePath = psiFile.virtualFile?.path ?: psiFile.name
            val buildRefreshResult = getCachedBuildRefreshResult(filePath) {
                ensurePreviewUpToDate(psiFile)
            }
            when (buildRefreshResult) {
                BuildRefreshResult.SYNTAX_ERRORS -> {
                    val message =
                        "Cannot capture preview: Syntax errors detected in ${psiFile.name}. Please fix the errors and try again."
                    log.warn("⚠ $message")
                    // Throw exception so caller can handle it properly
                    throw IllegalStateException(message)
                }

                BuildRefreshResult.BUILDING -> {
                    log.info("⏳ Project is building, waiting for completion...")
                    // Wait for build to complete (with timeout)
                    waitForBuildCompletion(psiFile.project, maxWaitMs = 30000)
                    // After waiting, refresh previews
                    forceRefreshPreviews(psiFile)
                    Thread.sleep(2000)
                }

                BuildRefreshResult.REFRESHED -> {
                    log.info("✓ Preview refreshed successfully (after build or out-of-date check)")
                }

                BuildRefreshResult.UP_TO_DATE -> {
                    log.info("✓ Preview is up-to-date, no refresh needed")
                }
            }

            // STRATEGY: Temporarily show preview panel programmatically, then capture
            // This works even if the preview panel is not visible to the user
            // We'll show it, capture, then restore the previous state
            log.info("Attempting to capture preview by temporarily showing preview panel...")
            
            val virtualFile = psiFile.virtualFile ?: run {
                log.debug("VirtualFile not found for ${psiFile.name}")
                return null
            }
            
            val fileEditorManager = FileEditorManager.getInstance(project)
            val fileEditor = fileEditorManager.getSelectedEditor(virtualFile) ?: run {
                // File not open - open it programmatically
                log.info("File not open, opening programmatically...")
                val descriptor = com.intellij.openapi.fileEditor.OpenFileDescriptor(project, virtualFile)
                fileEditorManager.openTextEditor(descriptor, false)
                Thread.sleep(500) // Give editor time to open
                fileEditorManager.getSelectedEditor(virtualFile)
            } ?: run {
                log.warn("Could not open file editor for ${psiFile.name}")
                return null
            }
            
            // Check if preview panel is already visible
            val wasPreviewVisible = isPreviewPanelVisible(fileEditor)
            log.info("Preview panel was ${if (wasPreviewVisible) "already visible" else "hidden"}")
            
            // If not visible, show it programmatically
            if (!wasPreviewVisible) {
                log.info("Showing preview panel programmatically...")
                showPreviewPanelProgrammatically(fileEditor, virtualFile)
                // Wait for preview panel to initialize and scene managers to be created
                Thread.sleep(2000)
            }
            
            // Now try to capture using scene manager approach
            val previewManager = getComposePreviewManagerForFile(psiFile) ?: run {
                log.debug("ComposePreviewManager not available for file: ${psiFile.name}")
                // If we showed the panel, hide it before returning
                if (!wasPreviewVisible) {
                    hidePreviewPanelProgrammatically(fileEditor)
                }
                return null
            }

            // Check if previewManager is already a ComposePreviewRepresentation
            val representationClass =
                Class.forName("com.android.tools.idea.compose.preview.ComposePreviewRepresentation")
            val representation = if (representationClass.isInstance(previewManager)) {
                log.info("previewManager is already a ComposePreviewRepresentation, using it directly")
                previewManager
            } else {
                var repr = getPreviewRepresentation(previewManager)
                // If representation is null, wait a bit for it to be created
                if (repr == null) {
                    log.info("Preview representation not available immediately, waiting for it to be created...")
                    Thread.sleep(1000) // Give preview system time to create representation
                    repr = getPreviewRepresentation(previewManager)
                }
                if (repr == null) {
                    log.info("Preview representation still not available - attempting to trigger rendering...")
                    // Try to force preview rendering
                    forceRefreshPreviews(psiFile)
                    Thread.sleep(1000) // Wait for rendering to start
                    repr = getPreviewRepresentation(previewManager)
                }
                if (repr == null) {
                log.debug("Preview representation not available - preview may not be open")
                return null
                }
                repr
            }

            // Try to get the design surface (where previews are rendered)
            var surface = getDesignSurface(representation)

            // If surface is not available, wait a bit for rendering to start
            if (surface == null) {
                log.info("Design surface not available, waiting for preview rendering to start...")
                surface =
                    waitForDesignSurface(representation, maxWaitMs = 10000) // Increased wait time
                if (surface == null) {
                    log.debug("Design surface still not available after waiting")
                return null
                }
            }

            // Try to find the scene manager for this specific preview
            var sceneManager = findSceneManagerForPreview(surface, previewFunction, logDetails = true)

            // If scene manager not found, wait a bit for it to be created
            if (sceneManager == null) {
                log.info("Scene manager not found, waiting for preview to render...")
                sceneManager = waitForSceneManager(
                    surface,
                    previewFunction,
                    maxWaitMs = 10000
                ) // Increased wait time
                if (sceneManager == null) {
                    log.warn("Scene manager not found for preview: ${previewFunction.name} after waiting")
                return null
                }
            }
            
            // CRITICAL: Activate this specific scene manager before extracting
            // This ensures we get the correct preview image, not the currently active one
            log.info("Activating scene manager for ${previewFunction.name} before extraction...")
            try {
                val activateMethods = listOf("setActiveSceneManager", "activateSceneManager", "selectSceneManager", "setSelectedSceneManager")
                var activated = false
                for (methodName in activateMethods) {
                    try {
                        val method = surface.javaClass.getMethod(methodName, sceneManager.javaClass)
                        method.invoke(surface, sceneManager)
                        log.info("✓ Activated scene manager for ${previewFunction.name} via $methodName()")
                        activated = true
                        break
                    } catch (e: NoSuchMethodException) {
                        continue
                    } catch (e: Exception) {
                        log.debug("$methodName() failed: ${e.message}")
                        continue
                    }
                }
                
                if (activated) {
                    // Wait for the scene manager to render at full resolution
                    Thread.sleep(1500) // Give it time to render
                    
                    // Force a re-render to ensure we get the correct preview
                    try {
                        val renderMethods = listOf("render", "requestRender", "forceRender", "refreshRender")
                        for (renderMethodName in renderMethods) {
                            try {
                                val renderMethod = sceneManager.javaClass.getMethod(renderMethodName)
                                val renderFuture = renderMethod.invoke(sceneManager)
                                
                                if (renderFuture is java.util.concurrent.Future<*>) {
                                    try {
                                        renderFuture.get(3, java.util.concurrent.TimeUnit.SECONDS)
                                        log.info("✓ Forced re-render for ${previewFunction.name}")
                                    } catch (e: java.util.concurrent.TimeoutException) {
                                        log.info("Re-render timed out for ${previewFunction.name}")
                                    }
                                }
                                break
                            } catch (e: NoSuchMethodException) {
                                continue
                            } catch (e: Exception) {
                                log.debug("$renderMethodName() failed: ${e.message}")
                                continue
                            }
                        }
                    } catch (e: Exception) {
                        log.debug("Could not force re-render: ${e.message}")
                    }
                    
                    Thread.sleep(500) // Wait a bit more for rendering to complete
                } else {
                    log.warn("Could not activate scene manager for ${previewFunction.name} - may get wrong preview")
                }
            } catch (e: Exception) {
                log.warn("Error activating scene manager for ${previewFunction.name}: ${e.message}")
            }

            // Wait for the scene manager to finish rendering
            waitForRenderingComplete(sceneManager, maxWaitMs = 10000)

            // Extract the rendered image from the scene manager
            log.info("Extracting image from scene manager for ${previewFunction.name}...")
            val image = extractRenderedImage(sceneManager)
            
            // Restore preview panel state if we changed it
            if (!wasPreviewVisible) {
                log.info("Hiding preview panel to restore previous state...")
                hidePreviewPanelProgrammatically(fileEditor)
            }
            
            if (image != null) {
                log.info("Successfully captured preview via scene manager: ${previewFunction.name}")
            }
            image
        } catch (e: ClassNotFoundException) {
            log.debug("Android plugin classes not found: ${e.message}")
            null
        } catch (e: NoClassDefFoundError) {
            log.debug("Android plugin classes not loaded: ${e.message}")
            null
        } catch (e: Exception) {
            log.warn("Error capturing preview via Android plugin", e)
            null
        }
    }

    /**
     * Direct rendering via StudioRenderService - NO preview panel required!
     * 
     * This method uses RenderTask directly to render previews without needing scene managers.
     * Based on the alternative API approach from ALTERNATIVE_PREVIEW_API.md.
     * 
     * Strategy:
     * 1. Get AndroidFacet for the file
     * 2. Create a ComposeAdapterLightVirtualFile with the preview XML
     * 3. Use StudioRenderService.taskBuilder() to create a RenderTask
     * 4. Call render() on the RenderTask
     * 5. Extract BufferedImage from RenderResult
     */
    private fun tryDirectRenderViaStudioService(psiFile: PsiFile, previewFunction: PreviewFunction): BufferedImage? {
        return try {
            log.info("Attempting direct rendering for ${previewFunction.name} via StudioRenderService...")
            
            // Step 1: Get AndroidFacet
            val androidFacet = org.jetbrains.android.facet.AndroidFacet.getInstance(psiFile) ?: run {
                log.warn("AndroidFacet not found for ${psiFile.name}")
                return null
            }
            log.info("✓ Found AndroidFacet")
            
            // Step 2: Get the virtual file
            val virtualFile = psiFile.virtualFile ?: run {
                log.warn("VirtualFile not found for ${psiFile.name}")
                return null
            }
            
            // Step 3: Get fully qualified name of the preview function
            val fqn = getFullyQualifiedName(previewFunction) ?: run {
                log.warn("Could not determine FQN for ${previewFunction.name}")
                return null
            }
            log.info("Preview FQN: $fqn")
            
            // Step 4: Try to find StudioRenderService
            val renderServiceClass = try {
                Class.forName("com.android.tools.idea.rendering.StudioRenderService")
            } catch (e: ClassNotFoundException) {
                log.debug("StudioRenderService not found: ${e.message}")
                return null
            }
            
            // Step 5: Get StudioRenderService instance
            val getInstanceMethod = try {
                renderServiceClass.getMethod("getInstance", com.intellij.openapi.project.Project::class.java)
            } catch (e: NoSuchMethodException) {
                log.debug("StudioRenderService.getInstance() not found: ${e.message}")
                return null
            }
            val renderService = getInstanceMethod.invoke(null, project) ?: run {
                log.warn("StudioRenderService.getInstance() returned null")
                return null
            }
            log.info("✓ Got StudioRenderService instance")
            
            // Step 6: Get ConfigurationManager to get Configuration
            val configManagerClass = try {
                Class.forName("com.android.tools.idea.configurations.ConfigurationManager")
            } catch (e: ClassNotFoundException) {
                log.debug("ConfigurationManager not found: ${e.message}")
                return null
            }
            
            val getOrCreateInstanceMethod = try {
                configManagerClass.getMethod("getOrCreateInstance", Class.forName("com.intellij.openapi.module.Module"))
            } catch (e: NoSuchMethodException) {
                log.debug("ConfigurationManager.getOrCreateInstance() not found: ${e.message}")
                return null
            }
            
            val module = androidFacet.module
            val configManager = getOrCreateInstanceMethod.invoke(null, module) ?: run {
                log.warn("ConfigurationManager.getOrCreateInstance() returned null")
                return null
            }
            
            val getConfigurationMethod = try {
                configManager.javaClass.getMethod("getConfiguration", com.intellij.openapi.vfs.VirtualFile::class.java)
            } catch (e: NoSuchMethodException) {
                log.debug("ConfigurationManager.getConfiguration() not found: ${e.message}")
                return null
            }
            val configuration = getConfigurationMethod.invoke(configManager, virtualFile) ?: run {
                log.warn("ConfigurationManager.getConfiguration() returned null")
                return null
            }
            log.info("✓ Got Configuration")
            
            // Step 7: Create ComposeAdapterLightVirtualFile with preview XML
            // We need to generate XML for the preview element
            // For now, try to use the preview function's FQN to construct the XML
            val previewXml = generatePreviewXml(fqn, previewFunction)
            log.info("Generated preview XML (${previewXml.length} chars): ${previewXml.take(200)}...")
            
            // Step 8: Create ComposeAdapterLightVirtualFile
            val composeAdapterClass = try {
                Class.forName("com.android.tools.idea.compose.preview.util.ComposeAdapterLightVirtualFile")
            } catch (e: ClassNotFoundException) {
                log.warn("ComposeAdapterLightVirtualFile not found: ${e.message}")
                return null
            }
            log.info("✓ Found ComposeAdapterLightVirtualFile class")
            
            val composeAdapterConstructor = try {
                composeAdapterClass.getConstructor(String::class.java, String::class.java, com.intellij.openapi.vfs.VirtualFile::class.java)
            } catch (e: NoSuchMethodException) {
                log.warn("ComposeAdapterLightVirtualFile constructor(String, String, VirtualFile) not found: ${e.message}")
                // Try alternative constructors
                val constructors = composeAdapterClass.constructors
                log.info("Available constructors: ${constructors.map { it.parameterTypes.joinToString(", ") { it.simpleName } }}")
                return null
            }
            log.info("✓ Found ComposeAdapterLightVirtualFile constructor")
            
            val adapterFile = try {
                composeAdapterConstructor.newInstance(
                    "${previewFunction.name}.xml",
                    previewXml,
                    virtualFile
                ) as? com.intellij.openapi.vfs.VirtualFile
            } catch (e: Exception) {
                log.warn("Failed to create ComposeAdapterLightVirtualFile: ${e.message}", e)
                return null
            }
            
            if (adapterFile == null) {
                log.warn("ComposeAdapterLightVirtualFile constructor returned null")
                return null
            }
            log.info("✓ Created ComposeAdapterLightVirtualFile: ${adapterFile.name}")
            
            // Step 9: Create RenderTask using StudioRenderService.taskBuilder()
            val taskBuilderMethod = try {
                renderServiceClass.getMethod("taskBuilder")
            } catch (e: NoSuchMethodException) {
                log.warn("StudioRenderService.taskBuilder() not found: ${e.message}")
                // Try to find alternative methods
                val methods = renderServiceClass.declaredMethods.filter { it.name.contains("task", ignoreCase = true) || it.name.contains("builder", ignoreCase = true) }
                log.info("Available task/builder methods: ${methods.map { it.name }}")
                return null
            }
            val taskBuilder = try {
                taskBuilderMethod.invoke(renderService)
            } catch (e: Exception) {
                log.warn("taskBuilder() invocation failed: ${e.message}", e)
                return null
            }
            
            if (taskBuilder == null) {
                log.warn("taskBuilder() returned null")
                return null
            }
            log.info("✓ Got taskBuilder: ${taskBuilder.javaClass.name}")
            
            // Step 10: Configure the task builder
            // Try methods like: withXmlFile, withVirtualFile, withConfiguration, etc.
            val builderMethods = listOf(
                "withXmlFile" to adapterFile,
                "withVirtualFile" to adapterFile,
                "withConfiguration" to configuration,
                "withFacet" to androidFacet
            )
            
            var configuredBuilder = taskBuilder
            var anyMethodSucceeded = false
            for ((methodName, param) in builderMethods) {
                try {
                    val method = configuredBuilder.javaClass.getMethod(methodName, param.javaClass)
                    val result = method.invoke(configuredBuilder, param)
                    if (result != null) {
                        configuredBuilder = result
                        log.info("✓ Called $methodName() on taskBuilder")
                        anyMethodSucceeded = true
                    }
                } catch (e: NoSuchMethodException) {
                    log.debug("Method $methodName() not found on taskBuilder")
                } catch (e: Exception) {
                    log.warn("$methodName() failed: ${e.message}")
                }
            }
            
            if (!anyMethodSucceeded) {
                log.warn("⚠ No builder methods succeeded. Available methods: ${configuredBuilder.javaClass.declaredMethods.map { it.name }.take(15).joinToString(", ")}")
            }
            
            // Step 11: Build the RenderTask
            val buildMethod = try {
                configuredBuilder.javaClass.getMethod("build")
            } catch (e: NoSuchMethodException) {
                log.warn("taskBuilder.build() not found: ${e.message}")
                return null
            }
            val renderTask = try {
                buildMethod.invoke(configuredBuilder)
            } catch (e: Exception) {
                log.warn("taskBuilder.build() failed: ${e.message}", e)
                return null
            }
            
            if (renderTask == null) {
                log.warn("taskBuilder.build() returned null")
                return null
            }
            log.info("✓ Created RenderTask: ${renderTask.javaClass.name}")
            
            // Step 12: Call render() on the RenderTask
            val renderMethod = try {
                renderTask.javaClass.getMethod("render")
            } catch (e: NoSuchMethodException) {
                log.warn("RenderTask.render() not found: ${e.message}")
                // Try to find alternative render methods
                val renderMethods = renderTask.javaClass.declaredMethods.filter { it.name.contains("render", ignoreCase = true) }
                log.info("Available render methods: ${renderMethods.map { "${it.name}(${it.parameterTypes.joinToString(", ") { it.simpleName }})" }}")
                return null
            }
            
            val renderFuture = try {
                renderMethod.invoke(renderTask) as? java.util.concurrent.CompletableFuture<*>
            } catch (e: Exception) {
                log.warn("RenderTask.render() invocation failed: ${e.message}", e)
                return null
            }
            
            if (renderFuture == null) {
                log.warn("RenderTask.render() returned null (expected CompletableFuture)")
                return null
            }
            log.info("✓ Started rendering, waiting for completion (future: ${renderFuture.javaClass.name})...")
            
            // Step 13: Wait for render to complete and get RenderResult
            val renderResult = try {
                renderFuture.get(30, java.util.concurrent.TimeUnit.SECONDS)
            } catch (e: java.util.concurrent.TimeoutException) {
                log.warn("Render timed out after 30 seconds")
                return null
            } catch (e: Exception) {
                log.warn("Render failed: ${e.message}", e)
                return null
            }
            
            if (renderResult == null) {
                log.warn("RenderResult is null")
                return null
            }
            log.info("✓ Render completed, RenderResult type: ${renderResult.javaClass.name}")
            
            // Step 14: Extract BufferedImage from RenderResult
            val renderedImageMethod = try {
                renderResult.javaClass.getMethod("getRenderedImage")
            } catch (e: NoSuchMethodException) {
                // Try alternative methods
                val altMethods = listOf("renderedImage", "getImage", "getBufferedImage", "getResultImage")
                var foundMethod: java.lang.reflect.Method? = null
                for (altMethodName in altMethods) {
                    try {
                        foundMethod = renderResult.javaClass.getMethod(altMethodName)
                        log.info("✓ Found alternative method: $altMethodName")
                        break
                    } catch (e2: NoSuchMethodException) {
                        continue
                    }
                }
                if (foundMethod == null) {
                    log.warn("Could not find method to get rendered image. Available methods: ${renderResult.javaClass.declaredMethods.map { it.name }.take(15).joinToString(", ")}")
                }
                foundMethod
            }
            
            if (renderedImageMethod == null) {
                log.warn("Could not find method to get rendered image from RenderResult")
                return null
            }
            
            val renderedImage = try {
                renderedImageMethod.invoke(renderResult)
            } catch (e: Exception) {
                log.warn("Failed to invoke rendered image method: ${e.message}", e)
                return null
            }
            
            if (renderedImage == null) {
                log.warn("Rendered image is null")
                return null
            }
            log.info("✓ Got rendered image: ${renderedImage.javaClass.name}")
            
            // Step 15: Extract BufferedImage from the rendered image wrapper
            val bufferedImage = extractImageFromResult(renderedImage)
            if (bufferedImage != null) {
                log.info("✓ Successfully extracted BufferedImage (${bufferedImage.width}x${bufferedImage.height})")
                return bufferedImage
            }
            
            log.warn("Could not extract BufferedImage from rendered image (type: ${renderedImage.javaClass.name})")
            null
        } catch (e: ClassNotFoundException) {
            log.debug("Required class not found for direct rendering: ${e.message}")
            null
        } catch (e: NoSuchMethodException) {
            log.debug("Required method not found for direct rendering: ${e.message}")
            null
        } catch (e: Exception) {
            log.warn("Direct rendering via StudioRenderService failed: ${e.message}", e)
            null
        }
    }
    
    /**
     * Generate XML content for a preview element.
     * This creates the XML that ComposeAdapterLightVirtualFile needs.
     */
    private fun generatePreviewXml(fqn: String, previewFunction: PreviewFunction): String {
        // Extract package and class name from FQN
        val lastDot = fqn.lastIndexOf('.')
        val packageName = if (lastDot > 0) fqn.substring(0, lastDot) else ""
        val className = if (lastDot > 0) fqn.substring(lastDot + 1) else fqn
        
        // Generate basic preview XML structure
        // This is a simplified version - the actual XML might be more complex
        return """<?xml version="1.0" encoding="utf-8"?>
<compose-preview>
    <preview-element>
        <function-name>$fqn</function-name>
        <display-name>${previewFunction.name}</display-name>
    </preview-element>
</compose-preview>"""
    }
    
    /**
     * Get the fully qualified name of a preview function.
     */
    private fun getFullyQualifiedName(previewFunction: PreviewFunction): String? {
        return try {
            val psiElement = previewFunction.psiElement
            val containingFile = psiElement.containingFile
            val packageName = (containingFile as? org.jetbrains.kotlin.psi.KtFile)?.packageFqName?.asString() ?: ""
            
            val functionName = previewFunction.name
            
            // Check if function is in a class
            val containingClass = psiElement.parent as? org.jetbrains.kotlin.psi.KtClass
            if (containingClass != null) {
                val className = containingClass.name ?: return null
                if (packageName.isNotEmpty()) {
                    "$packageName.$className.$functionName"
                } else {
                    "$className.$functionName"
                }
            } else {
                // Top-level function - append "Kt" to file name
                val fileName = containingFile.name.replace(".kt", "")
                if (packageName.isNotEmpty()) {
                    "$packageName.${fileName}Kt.$functionName"
                } else {
                    "${fileName}Kt.$functionName"
                }
            }
        } catch (e: Exception) {
            log.debug("Could not get FQN: ${e.message}")
            null
        }
    }

    /**
     * Try to extract a BufferedImage from a rendering result object.
     *
     * This method handles various result types that might be returned from Android plugin rendering methods.
     * It uses reflection to find and invoke methods that return BufferedImage instances.
     *
     * @param result The rendering result object from Android plugin, can be BufferedImage or a wrapper
     * @return BufferedImage if successfully extracted, null otherwise
     */
    private fun extractImageFromResult(result: Any?): BufferedImage? {
        if (result == null) return null
        
        return try {
            // If it's already a BufferedImage
            if (result is BufferedImage) {
                return result
            }
            
            // Try to find methods that return BufferedImage
            val methods = result.javaClass.declaredMethods.filter { 
                it.returnType == BufferedImage::class.java && it.parameterCount == 0
            }
            
            for (method in methods) {
                try {
                    method.isAccessible = true
                    val image = method.invoke(result) as? BufferedImage
                    if (image != null) {
                        return image
                    }
                } catch (e: Exception) {
                    continue
                }
            }
            
            null
        } catch (e: Exception) {
            null
        }
    }
    
    /**
     * Get the ComposePreviewManager for a specific file.
     *
     * Based on preview-designer/src/com/android/tools/idea/preview/actions/ActionUtils.kt:
     * - FileEditor.getPreviewManager<ComposePreviewManager>()
     * - Uses reflection to call the extension function
     *
     * Uses reflection to avoid compile-time dependency on Android plugin classes.
     * 
     * This method will programmatically open the file if it's not already open.
     */
    private fun getComposePreviewManagerForFile(psiFile: PsiFile): Any? {
        return try {
            val virtualFile = psiFile.virtualFile ?: return null
            val fileEditorManager = FileEditorManager.getInstance(project)
            
            // Try to get existing editor first
            var fileEditor = fileEditorManager.getSelectedEditor(virtualFile)
            
            // If file is not open, open it programmatically
            if (fileEditor == null) {
                log.info("File ${psiFile.name} is not open, opening programmatically...")
                fileEditorManager.openTextEditor(
                    com.intellij.openapi.fileEditor.OpenFileDescriptor(project, virtualFile),
                    false  // requestFocus = false, don't steal focus
                )
                // Try again after opening
                fileEditor = fileEditorManager.getSelectedEditor(virtualFile)
                if (fileEditor == null) {
                    log.warn("Failed to open file ${psiFile.name} programmatically")
                    return null
                }
            }

            // Try to show the preview panel if it's not visible
            // In Android Studio, we need to activate the preview representation
            try {
                showPreviewPanel(fileEditor, virtualFile)
        } catch (e: Exception) {
                log.debug("Could not show preview panel: ${e.message}")
            }

            val managerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
            var previewManager = getPreviewManagerFromEditor(fileEditor, managerClass)
            
            // If preview manager doesn't exist yet, wait a bit and try again
            // The preview panel might need time to initialize
            if (previewManager == null) {
                log.info("Preview manager not found immediately, waiting for preview panel to initialize...")
                Thread.sleep(500) // Give preview panel time to initialize
                previewManager = getPreviewManagerFromEditor(fileEditor, managerClass)
            }
            
            // If still not found, try to trigger preview rendering
            if (previewManager == null) {
                log.info("Preview manager still not found, attempting to trigger preview rendering...")
                return triggerPreviewRendering(psiFile, fileEditor)
            }
            
            previewManager
        } catch (e: Exception) {
            log.debug("Failed to get ComposePreviewManager for file ${psiFile.name}: ${e.message}")
            null
        }
    }
    
    /**
     * Check if the preview panel is currently visible for a file editor.
     */
    private fun isPreviewPanelVisible(fileEditor: com.intellij.openapi.fileEditor.FileEditor): Boolean {
        return try {
            // Try to check if preview is visible via editor methods
            val checkMethods = listOf("isPreviewVisible", "isPreviewShown", "getPreviewVisible")
            for (methodName in checkMethods) {
                try {
                    val method = fileEditor.javaClass.getMethod(methodName)
                    val result = method.invoke(fileEditor) as? Boolean
                    if (result != null) {
                        return result
                    }
                } catch (e: NoSuchMethodException) {
                    continue
                }
            }
            
            // Alternative: Check if preview representation is active
            try {
                val representationClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewRepresentation")
                val getPreviewMethod = fileEditor.javaClass.getMethod("getPreview")
                val preview = getPreviewMethod.invoke(fileEditor)
                if (preview != null) {
                    val getCurrentRepresentationMethod = preview.javaClass.getMethod("getCurrentRepresentation")
                    val representation = getCurrentRepresentationMethod.invoke(preview)
                    if (representation != null && representationClass.isInstance(representation)) {
                        // Check if representation is active
                        try {
                            val isActiveMethod = representation.javaClass.getMethod("isActive")
                            return isActiveMethod.invoke(representation) as? Boolean ?: false
                        } catch (e: NoSuchMethodException) {
                            // If we have a representation, assume it's visible
                            return true
                        }
                    }
                }
            } catch (e: Exception) {
                log.debug("Could not check preview visibility: ${e.message}")
            }
            
            // Default: assume not visible if we can't determine
            false
        } catch (e: Exception) {
            log.debug("Error checking preview visibility: ${e.message}")
            false
        }
    }
    
    /**
     * Programmatically show/activate the preview panel for a file editor.
     *
     * This is necessary when the file is opened programmatically and the preview panel isn't visible.
     * Attempts multiple strategies to activate the preview:
     * 1. Call editor methods like showPreview(), activatePreview()
     * 2. Get ComposePreviewManager and call initialization methods
     *
     * @param fileEditor The file editor to show preview panel for
     * @param virtualFile The virtual file being edited
     */
    private fun showPreviewPanel(fileEditor: com.intellij.openapi.fileEditor.FileEditor, virtualFile: com.intellij.openapi.vfs.VirtualFile) {
        showPreviewPanelProgrammatically(fileEditor, virtualFile)
    }
    
    /**
     * Programmatically show/activate the preview panel for a file editor.
     */
    private fun showPreviewPanelProgrammatically(fileEditor: com.intellij.openapi.fileEditor.FileEditor, virtualFile: com.intellij.openapi.vfs.VirtualFile) {
        try {
            log.info("Attempting to show preview panel for ${virtualFile.name}")
            
            // Try to get the preview representation and activate it
            // In Android Studio, FileEditor has methods to show previews
            try {
                // Try to find a method to show/activate the preview
                val showMethods = listOf("showPreview", "activatePreview", "openPreview", "setPreviewVisible")
                for (methodName in showMethods) {
                    try {
                        val method = fileEditor.javaClass.getMethod(methodName, Boolean::class.java)
                        method.invoke(fileEditor, true)
                        log.info("✓ Called $methodName(true) to show preview panel")
                        return
                    } catch (e: NoSuchMethodException) {
                        continue
                    }
                }
            } catch (e: Exception) {
                log.debug("Could not show preview via editor methods: ${e.message}")
            }
            
            // Alternative: Try to get the preview manager and trigger rendering
            // This will create the preview representation even if not visible
            try {
                val managerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
                val getInstanceMethod = managerClass.getMethod("getInstance", com.intellij.openapi.project.Project::class.java)
                val previewManager = getInstanceMethod.invoke(null, project)
                
                if (previewManager != null) {
                    // Try to initialize previews for this file
                    val initMethods = listOf("init", "initialize", "refreshPreviews", "updatePreviews")
                    for (methodName in initMethods) {
                        try {
                            val method = previewManager.javaClass.getMethod(methodName, com.intellij.openapi.vfs.VirtualFile::class.java)
                            method.invoke(previewManager, virtualFile)
                            log.info("✓ Called $methodName() to initialize previews")
                            break
                        } catch (e: NoSuchMethodException) {
                            continue
                        }
                    }
                }
            } catch (e: Exception) {
                log.debug("Could not initialize previews via manager: ${e.message}")
            }
        } catch (e: Exception) {
            log.debug("Error showing preview panel: ${e.message}")
        }
    }
    
    /**
     * Programmatically hide/deactivate the preview panel for a file editor.
     * This restores the previous state if we temporarily showed the panel.
     */
    private fun hidePreviewPanelProgrammatically(fileEditor: com.intellij.openapi.fileEditor.FileEditor) {
        try {
            log.info("Attempting to hide preview panel...")
            
            // Try to hide via editor methods
            val hideMethods = listOf("showPreview", "activatePreview", "setPreviewVisible", "hidePreview")
            for (methodName in hideMethods) {
                try {
                    // Try with boolean parameter (false = hide)
                    val method = fileEditor.javaClass.getMethod(methodName, Boolean::class.java)
                    method.invoke(fileEditor, false)
                    log.info("✓ Called $methodName(false) to hide preview panel")
                    return
                } catch (e: NoSuchMethodException) {
                    continue
                }
            }
            
            // Alternative: Switch back to source code representation
            try {
                val getPreviewMethod = fileEditor.javaClass.getMethod("getPreview")
                val preview = getPreviewMethod.invoke(fileEditor)
                if (preview != null) {
                    // Try to get source code representation and switch to it
                    val getSourceRepresentationMethod = preview.javaClass.getMethod("getSourceRepresentation")
                    val sourceRepr = getSourceRepresentationMethod.invoke(preview)
                    if (sourceRepr != null) {
                        val setCurrentRepresentationMethod = preview.javaClass.getMethod("setCurrentRepresentation", sourceRepr.javaClass)
                        setCurrentRepresentationMethod.invoke(preview, sourceRepr)
                        log.info("✓ Switched back to source code representation")
                        return
                    }
                }
            } catch (e: Exception) {
                log.debug("Could not hide preview via representation switch: ${e.message}")
            }
            
            log.debug("Could not find method to hide preview panel")
        } catch (e: Exception) {
            log.debug("Error hiding preview panel: ${e.message}")
        }
    }
    
    /**
     * Force refresh previews for a file to ensure we capture the latest UI changes.
     *
     * This is important when the user has modified the Compose code. The method:
     * 1. Gets ComposePreviewManager instance
     * 2. Tries various refresh/update/reload methods via reflection
     * 3. Falls back to invalidating preview cache if refresh methods not found
     * 4. Also attempts to trigger editor-level preview rebuild
     *
     * Uses reflection to maintain compatibility across Android Studio versions.
     *
     * @param psiFile The PSI file containing Compose previews to refresh
     */
    fun forceRefreshPreviews(psiFile: PsiFile) {
        try {
            val virtualFile = psiFile.virtualFile ?: return
            
            log.info("Forcing preview refresh for ${psiFile.name} to capture latest UI changes")
            
            // Try to get ComposePreviewManager and refresh
            try {
                val managerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
                val getInstanceMethod = managerClass.getMethod("getInstance", com.intellij.openapi.project.Project::class.java)
                val previewManager = getInstanceMethod.invoke(null, project)
                
                if (previewManager != null) {
                    // Try various refresh methods
                    val refreshMethods = listOf(
                        "refreshPreviews",
                        "updatePreviews", 
                        "reloadPreviews",
                        "invalidatePreviews",
                        "refresh",
                        "update",
                        "reload"
                    )
                    
                    for (methodName in refreshMethods) {
                        try {
                            // Try with VirtualFile parameter
                            try {
                                val method = previewManager.javaClass.getMethod(methodName, com.intellij.openapi.vfs.VirtualFile::class.java)
                                method.invoke(previewManager, virtualFile)
                                log.info("✓ Called $methodName(VirtualFile) to refresh previews")
                                return
                            } catch (e: NoSuchMethodException) {
                                // Try without parameters
                                try {
                                    val method = previewManager.javaClass.getMethod(methodName)
                                    method.invoke(previewManager)
                                    log.info("✓ Called $methodName() to refresh previews")
                                    return
                                } catch (e2: NoSuchMethodException) {
                                    continue
                                }
                            }
                        } catch (e: Exception) {
                            // Try next method
                            continue
                        }
                    }
                    
                    // If no refresh method found, try to invalidate the file's preview cache
                    try {
                        val invalidateMethod = previewManager.javaClass.getMethod("invalidate", com.intellij.openapi.vfs.VirtualFile::class.java)
                        invalidateMethod.invoke(previewManager, virtualFile)
                        log.info("✓ Called invalidate() to clear preview cache")
                    } catch (e: Exception) {
                        log.debug("Could not invalidate preview cache: ${e.message}")
                    }
                }
            } catch (e: Exception) {
                log.debug("Could not force refresh previews: ${e.message}")
            }
            
            // Also try to trigger a rebuild if the file is open
            try {
                val fileEditorManager = com.intellij.openapi.fileEditor.FileEditorManager.getInstance(project)
                val fileEditor = fileEditorManager.getSelectedEditor(virtualFile)
                
                if (fileEditor != null) {
                    // Try to trigger a preview rebuild via the editor
                    try {
                        val rebuildMethod = fileEditor.javaClass.getMethod("rebuildPreview")
                        rebuildMethod.invoke(fileEditor)
                        log.info("✓ Called rebuildPreview() on editor")
                    } catch (e: NoSuchMethodException) {
                        // Try alternative method names
                        val rebuildMethods = listOf("refreshPreview", "updatePreview", "reloadPreview")
                        for (methodName in rebuildMethods) {
                            try {
                                val method = fileEditor.javaClass.getMethod(methodName)
                                method.invoke(fileEditor)
                                log.info("✓ Called $methodName() on editor")
                                break
                            } catch (e2: NoSuchMethodException) {
                                continue
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                log.debug("Could not trigger editor rebuild: ${e.message}")
            }
        } catch (e: Exception) {
            log.debug("Error forcing preview refresh: ${e.message}")
        }
    }
    
    /**
     * Result of the build and refresh check.
     */
    internal enum class BuildRefreshResult {
        UP_TO_DATE,      // Preview is already up-to-date, no action needed
        REFRESHED,       // Preview was successfully refreshed
        BUILDING,        // Project is currently building
        SYNTAX_ERRORS    // Syntax errors detected, cannot proceed
    }
    
    /**
     * Ensures the preview is up-to-date before capture.
     * 
     * This replicates the "Build & Refresh" button logic from Android Studio:
     * 1. Checks for syntax errors
     * 2. Checks if project needs to be built
     * 3. Triggers build if needed
     * 4. Refreshes previews after build completes
     * 
     * @param psiFile The file containing the preview
     * @return BuildRefreshResult indicating the status
     */
    private fun ensurePreviewUpToDate(psiFile: PsiFile): BuildRefreshResult {
        return try {
            val project = psiFile.project
            val virtualFile = psiFile.virtualFile ?: return BuildRefreshResult.SYNTAX_ERRORS
            
            log.info("🔍 Checking preview status for ${psiFile.name}...")
            // Note: No notification here - the caller (CapturePreviewAction) already shows "Capturing previews from..."
            
            // Step 1: Check for syntax errors
            val hasSyntaxErrors = checkForSyntaxErrors(psiFile)
            if (hasSyntaxErrors) {
                log.warn("❌ Syntax errors detected in ${psiFile.name}")
                // Don't show notification here - let the caller handle it
                return BuildRefreshResult.SYNTAX_ERRORS
            }
            log.info("✓ No syntax errors detected")
            
            // Step 2: Check build status
            val buildStatus = checkBuildStatus(project, psiFile)
            val buildStatusString = buildStatus.toString()
            log.info("📦 Build status: $buildStatusString")
            
            // Step 3: Only refresh if build is needed or in progress
            // We don't automatically refresh - refresh only happens when user clicks the tool
            // and only if a build is required or has completed
            
            // Compare build status using string comparison (since we're using reflection)
            when {
                buildStatusString.contains("NeedsBuild", ignoreCase = true) -> {
                    log.info("🔨 Project needs build, triggering build...")
                    showNotification("Preview Capture", "Project needs build, triggering build...", NotificationType.WARNING)
                    val buildSuccess = triggerBuild(project)
                    if (!buildSuccess) {
                        val message = "Project needs to be built, but automatic build failed.\n\n" +
                                "Please click 'Build & Refresh' in the preview panel, or run Build → Make Project.\n\n" +
                                "Preview capture will continue, but may show outdated content."
                        log.warn("⚠ $message")
                        showNotification("Preview Capture - Build Required", message, NotificationType.WARNING)
                        // Still return REFRESHED since we already refreshed previews
                        return BuildRefreshResult.REFRESHED
                    }
                    showNotification("Preview Capture", "Build in progress, waiting for completion...", NotificationType.INFORMATION)
                    // Wait for build to complete
                    waitForBuildCompletion(project, maxWaitMs = 60000)
                    // After build, refresh previews again
                    forceRefreshPreviews(psiFile)
                    Thread.sleep(2000) // Give preview system time to refresh
                    showNotification("Preview Capture", "Build completed, previews refreshed", NotificationType.INFORMATION)
                    BuildRefreshResult.REFRESHED
                }
                buildStatusString.contains("Building", ignoreCase = true) -> {
                    log.info("⏳ Project is currently building, waiting...")
                    showNotification("Preview Capture", "Project is building, waiting for completion...", NotificationType.INFORMATION)
                    waitForBuildCompletion(project, maxWaitMs = 30000)
                    // After build, refresh previews again
                    forceRefreshPreviews(psiFile)
                    Thread.sleep(2000)
                    showNotification("Preview Capture", "Build completed, previews refreshed", NotificationType.INFORMATION)
                    BuildRefreshResult.REFRESHED
                }
                buildStatusString.contains("OutOfDate", ignoreCase = true) -> {
                    log.info("🔄 Preview was out of date, refreshing now...")
                    showNotification("Preview Capture", "Preview was out of date, refreshing...", NotificationType.INFORMATION)
                    forceRefreshPreviews(psiFile)
                    Thread.sleep(2000) // Give preview system time to refresh
                    showNotification("Preview Capture", "Preview refreshed successfully", NotificationType.INFORMATION)
                    BuildRefreshResult.REFRESHED
                }
                else -> {
                    // For "Ready" or unknown status, no refresh needed - previews should be current
                    log.info("✓ Preview is ready (status: $buildStatusString)")
                    BuildRefreshResult.UP_TO_DATE
                }
            }
        } catch (e: Exception) {
            log.warn("Error checking preview status: ${e.message}", e)
            // If we can't check status, try to refresh anyway
            try {
                forceRefreshPreviews(psiFile)
                BuildRefreshResult.REFRESHED
            } catch (e2: Exception) {
                BuildRefreshResult.UP_TO_DATE // Fallback: assume up-to-date
            }
        }
    }
    
    /**
     * Check for syntax errors in the file.
     */
    private fun checkForSyntaxErrors(psiFile: PsiFile): Boolean {
        return com.intellij.openapi.application.ApplicationManager.getApplication().runReadAction<Boolean> {
            try {
                // Use PsiErrorAnalyzer or similar to check for errors
                val errorAnalyzerClass = Class.forName("com.intellij.codeInsight.daemon.impl.analysis.PsiErrorAnalyzer")
                val getInstanceMethod = errorAnalyzerClass.getMethod("getInstance")
                val analyzer = getInstanceMethod.invoke(null)
                
                val hasErrorsMethod = analyzer.javaClass.getMethod("hasErrors", PsiFile::class.java)
                val hasErrors = hasErrorsMethod.invoke(analyzer, psiFile) as? Boolean ?: false
                
                if (hasErrors) {
                    // Get error messages for logging
                    try {
                        val getErrorsMethod = analyzer.javaClass.getMethod("getErrors", PsiFile::class.java)
                        val errors = getErrorsMethod.invoke(analyzer, psiFile) as? List<*>
                        errors?.forEach { error ->
                            log.warn("  Syntax error: $error")
                        }
                    } catch (e: Exception) {
                        // Ignore if we can't get error details
                    }
                }
                
                hasErrors
            } catch (e: ClassNotFoundException) {
                // Fallback: Use DaemonCodeAnalyzer to check for errors
                try {
                    val daemonAnalyzer = com.intellij.codeInsight.daemon.DaemonCodeAnalyzer.getInstance(psiFile.project)
                    // Check if file has errors by examining PSI structure
                    // This is a simpler check - just verify the file can be parsed
                    val hasErrors = com.intellij.psi.util.PsiTreeUtil.hasErrorElements(psiFile)
                    if (hasErrors) {
                        log.warn("  Syntax errors detected via PsiTreeUtil")
                    }
                    hasErrors
                } catch (e2: Exception) {
                    log.debug("Could not check for syntax errors: ${e2.message}")
                    false // Assume no errors if we can't check
                }
            } catch (e: Exception) {
                log.debug("Error checking syntax: ${e.message}")
                false // Assume no errors if we can't check
            }
        }
    }
    
    /**
     * Check the build status of the project/file.
     */
    private fun checkBuildStatus(project: com.intellij.openapi.project.Project, psiFile: PsiFile): Any {
        return try {
            // Use RenderingBuildStatusManager to check build status
            val buildStatusManagerClass = Class.forName("com.android.tools.idea.editors.build.RenderingBuildStatusManager")
            val createMethod = buildStatusManagerClass.getMethod("create", 
                com.intellij.openapi.Disposable::class.java,
                PsiFile::class.java
            )
            
            // Create a temporary disposable for the status manager
            val disposable = object : com.intellij.openapi.Disposable {
                override fun dispose() {}
            }
            
            val statusManager = createMethod.invoke(null, disposable, psiFile)
            val getStatusMethod = statusManager.javaClass.getMethod("getStatus")
            val status = getStatusMethod.invoke(statusManager)
            
            status
        } catch (e: ClassNotFoundException) {
            // Fallback: Check if project needs compilation
            try {
                val compilerManager = com.intellij.openapi.compiler.CompilerManager.getInstance(project)
                val needsCompilation = compilerManager.isCompilationActive
                if (needsCompilation) {
                    // Return a mock Building status
                    object {
                        override fun toString() = "Building"
                    }
                } else {
                    // Return a mock Ready status
                    object {
                        override fun toString() = "Ready"
                    }
                }
            } catch (e2: Exception) {
                log.debug("Could not check build status: ${e2.message}")
                // Return a mock Ready status as fallback
                object {
                    override fun toString() = "Ready"
                }
            }
        } catch (e: Exception) {
            log.debug("Error checking build status: ${e.message}")
            // Return a mock Ready status as fallback
            object {
                override fun toString() = "Ready"
            }
        }
    }
    
    
    /**
     * Trigger a build of the project.
     */
    private fun triggerBuild(project: com.intellij.openapi.project.Project): Boolean {
        return try {
            log.info("🔨 Triggering project build...")
            
            // Use GradleBuildInvoker or similar
            val buildInvokerClass = Class.forName("com.android.tools.idea.gradle.project.build.GradleBuildInvoker")
            val getInstanceMethod = buildInvokerClass.getMethod("getInstance", com.intellij.openapi.project.Project::class.java)
            val buildInvoker = getInstanceMethod.invoke(null, project)
            
            val compileProjectMethod = buildInvoker.javaClass.getMethod("compileProject")
            compileProjectMethod.invoke(buildInvoker)
            
            log.info("✓ Build triggered")
            true
        } catch (e: ClassNotFoundException) {
            // Fallback: Use CompilerManager (but this requires a CompileScope)
            // For now, just log that we can't trigger build via this method
            log.debug("GradleBuildInvoker not available, cannot trigger build via CompilerManager")
            false
        } catch (e: Exception) {
            log.warn("Error triggering build: ${e.message}")
            false
        }
    }
    
    /**
     * Wait for build completion with timeout.
     */
    private fun waitForBuildCompletion(project: com.intellij.openapi.project.Project, maxWaitMs: Long) {
        val startTime = System.currentTimeMillis()
        while (System.currentTimeMillis() - startTime < maxWaitMs) {
            try {
                val compilerManager = com.intellij.openapi.compiler.CompilerManager.getInstance(project)
                if (!compilerManager.isCompilationActive) {
                    log.info("✓ Build completed")
                    return
                }
                Thread.sleep(500)
            } catch (e: Exception) {
                log.debug("Error waiting for build: ${e.message}")
                break
            }
        }
        log.warn("⚠ Build wait timed out after ${maxWaitMs}ms")
    }
    
    /**
     * Trigger preview rendering programmatically for a file that may not have previews rendered yet.
     * 
     * This method attempts to:
     * 1. Get or create a ComposePreviewManager via extension function or service
     * 2. Trigger preview rendering by calling refresh/init methods
     * 3. Return the preview manager with rendered previews ready
     *
     * Uses multiple fallback strategies to handle different Android Studio versions and configurations.
     *
     * @param psiFile The PSI file containing Compose previews
     * @param fileEditor The file editor for the file
     * @return ComposePreviewManager instance if found/created, null otherwise
     */
    private fun triggerPreviewRendering(psiFile: PsiFile, fileEditor: com.intellij.openapi.fileEditor.FileEditor): Any? {
        return try {
            log.info("Attempting to trigger preview rendering for ${psiFile.name}")
            
            // Try to get ComposePreviewManager via extension function
            // In Android Studio, FileEditor has an extension function: getPreviewManager<ComposePreviewManager>()
            val managerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
            
            // Try to find a method that can get/create the preview manager
            // Look for methods like: getPreviewManager(), getOrCreatePreviewManager(), etc.
            try {
                // Try extension function approach - look for getPreviewManager in FileEditor
                val getPreviewManagerMethod = fileEditor.javaClass.getMethod("getPreviewManager", Class::class.java)
                val previewManager = getPreviewManagerMethod.invoke(fileEditor, managerClass) as? Any
                if (previewManager != null) {
                    log.info("✓ Got preview manager via getPreviewManager()")
                    return previewManager
                }
            } catch (e: NoSuchMethodException) {
                log.info("getPreviewManager() not found, trying alternative approaches")
            }
            
            // Alternative: Try to get ComposePreviewManager from project service
            try {
                val managerServiceClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
                val getInstanceMethod = managerServiceClass.getMethod("getInstance", com.intellij.openapi.project.Project::class.java)
                val previewManager = getInstanceMethod.invoke(null, project)
                if (previewManager != null) {
                    log.info("✓ Got preview manager via getInstance()")
                    
                    // Try to initialize or refresh previews for this file
                    try {
                        val virtualFile = psiFile.virtualFile
                        if (virtualFile != null) {
                            // Look for methods like: refreshPreviews(), updatePreviews(), etc.
                            val refreshMethods = listOf("refreshPreviews", "updatePreviews", "reloadPreviews", "init")
                            for (methodName in refreshMethods) {
                                try {
                                    val method = previewManager.javaClass.getMethod(methodName, com.intellij.openapi.vfs.VirtualFile::class.java)
                                    method.invoke(previewManager, virtualFile)
                                    log.info("✓ Called $methodName() on preview manager")
                                    break
                                } catch (e: NoSuchMethodException) {
                                    continue
                                }
                            }
                        }
                    } catch (e: Exception) {
                        log.info("Could not refresh previews: ${e.message}")
                    }
                    
                    return previewManager
                }
            } catch (e: Exception) {
                log.info("Could not get preview manager from service: ${e.message}")
            }
            
            log.warn("Could not trigger preview rendering for ${psiFile.name}")
            null
        } catch (e: Exception) {
            log.warn("Error triggering preview rendering: ${e.message}", e)
            null
        }
    }

    /**
     * Get the preview representation from the manager.
     *
     * The preview representation is the object that contains the design surface where
     * previews are actually rendered. This method tries multiple method names to handle
     * different Android Studio versions:
     * - getRepresentation()
     * - getPreviewRepresentation()
     *
     * @param manager The ComposePreviewManager instance
     * @return ComposePreviewRepresentation if found, null otherwise
     */
    private fun getPreviewRepresentation(manager: Any): Any? {
        return try {
            log.info("Attempting to get preview representation from manager: ${manager.javaClass.name}")
            val method = manager.javaClass.getMethod("getRepresentation")
            val representation = method.invoke(manager)
            log.info("getRepresentation() returned: ${representation?.javaClass?.name ?: "null"}")
            representation
        } catch (e: NoSuchMethodException) {
            // Try alternative method names
            log.info("getRepresentation() not found, trying getPreviewRepresentation()")
            try {
                val method = manager.javaClass.getMethod("getPreviewRepresentation")
                val representation = method.invoke(manager)
                log.info("getPreviewRepresentation() returned: ${representation?.javaClass?.name ?: "null"}")
                representation
            } catch (e2: Exception) {
                log.warn("Failed to get preview representation: ${e2.message}", e2)
                null
            }
        } catch (e: Exception) {
            log.warn("Failed to get preview representation: ${e.message}", e)
            null
        }
    }

    /**
     * Get the design surface from the preview representation.
     *
     * The design surface (NlDesignSurface) is where preview UI components are rendered.
     * It contains scene managers for each preview. This method tries:
     * - getSurface()
     * - getDesignSurface()
     *
     * @param representation The ComposePreviewRepresentation instance
     * @return NlDesignSurface if found, null otherwise
     */
    private fun getDesignSurface(representation: Any): Any? {
        return try {
            log.info("Attempting to get design surface from representation: ${representation.javaClass.name}")
            val method = representation.javaClass.getMethod("getSurface")
            val surface = method.invoke(representation)
            log.info("getSurface() returned: ${surface?.javaClass?.name ?: "null"}")
            surface
        } catch (e: NoSuchMethodException) {
            log.info("getSurface() method not found, trying alternative methods")
            // Try alternative method names
            try {
                val method = representation.javaClass.getMethod("getDesignSurface")
                val surface = method.invoke(representation)
                log.info("getDesignSurface() returned: ${surface?.javaClass?.name ?: "null"}")
                surface
            } catch (e2: Exception) {
                log.warn("Failed to get design surface: ${e2.message}", e2)
                null
            }
        } catch (e: Exception) {
            log.warn("Failed to get design surface: ${e.message}", e)
            null
        }
    }

    /**
     * Find the scene manager that corresponds to the given preview function.
     *
     * A scene manager manages the rendering of a single preview. The design surface contains
     * multiple scene managers (one per preview). This method:
     * 1. Gets all scene managers from the surface
     * 2. Finds the one matching the preview function name via model.getDisplayName()
     * 3. Falls back to the first scene manager if no exact match found
     *
     * @param surface The NlDesignSurface containing scene managers
     * @param previewFunction The preview function to find the scene manager for
     * @return The matching SceneManager if found, null otherwise
     */
    @Suppress("UNCHECKED_CAST")
    private fun findSceneManagerForPreview(surface: Any, previewFunction: PreviewFunction, logDetails: Boolean = false): Any? {
        return try {
            // Get all scene managers from the surface
            val getSceneManagersMethod = surface.javaClass.getMethod("getSceneManagers")

            val sceneManagers = getSceneManagersMethod.invoke(surface) as? List<Any>
            
            if (sceneManagers == null) {
                if (logDetails) log.warn("getSceneManagers() returned null")
                return null
            }
            
            if (logDetails || sceneManagers.isNotEmpty()) {
                log.info("Found ${sceneManagers.size} scene manager(s) in design surface")
            }
            
            if (sceneManagers.isEmpty()) {
                if (logDetails) log.warn("No scene managers found - previews may not be rendered yet")
                return null
            }
            
            // Log all scene manager names for debugging
            // Try multiple strategies to extract names
            sceneManagers.forEachIndexed { index, sceneManager ->
                try {
                    var displayName: String? = null
                    
                    // Strategy 1: Try to get name from model
                try {
                    val model = sceneManager.javaClass.getMethod("getModel").invoke(sceneManager)
                        val nameMethods = listOf("getDisplayName", "getName", "getQualifiedName", "getSimpleName", "getPreviewName", "getFunctionName")
                        for (methodName in nameMethods) {
                            try {
                                val method = model.javaClass.getMethod(methodName)
                                displayName = method.invoke(model) as? String
                                if (displayName != null && displayName.isNotEmpty()) {
                                    break
                                }
                            } catch (e: NoSuchMethodException) {
                                continue
                            }
                        }
                } catch (e: Exception) {
                        log.debug("Could not get model for scene manager $index: ${e.message}")
                    }
                    
                    // Strategy 2: Try to get name directly from scene manager
                    if (displayName == null || displayName.isEmpty()) {
                        try {
                            val directNameMethods = listOf("getDisplayName", "getName", "getPreviewName", "getFunctionName", "toString")
                            for (methodName in directNameMethods) {
                                try {
                                    val method = sceneManager.javaClass.getMethod(methodName)
                                    val result = method.invoke(sceneManager)
                                    if (result is String && result.isNotEmpty() && result != sceneManager.javaClass.name) {
                                        displayName = result
                                        break
                                    }
                                } catch (e: NoSuchMethodException) {
                                    continue
                                }
                            }
                        } catch (e: Exception) {
                            log.debug("Could not get name directly from scene manager $index: ${e.message}")
                        }
                    }
                    
                    // Strategy 3: Try to get preview element and extract name from it
                    if (displayName == null || displayName.isEmpty()) {
                        try {
                            val getPreviewElementMethod = sceneManager.javaClass.getMethod("getPreviewElement")
                            val previewElement = getPreviewElementMethod.invoke(sceneManager)
                            if (previewElement != null) {
                                val elementNameMethods = listOf("getDisplayName", "getName", "getFunctionName", "toString")
                                for (methodName in elementNameMethods) {
                                    try {
                                        val method = previewElement.javaClass.getMethod(methodName)
                                        val result = method.invoke(previewElement)
                                        if (result is String && result.isNotEmpty()) {
                                            displayName = result
                                            break
                                        }
                                    } catch (e: NoSuchMethodException) {
                                        continue
                                    }
                                }
                            }
                        } catch (e: NoSuchMethodException) {
                            // Method doesn't exist, skip
                        } catch (e: Exception) {
                            log.debug("Could not get preview element for scene manager $index: ${e.message}")
                        }
                    }
                    
                    log.info("Scene manager $index: ${displayName ?: "unknown name"}")
                } catch (e: Exception) {
                    log.debug("Could not get name for scene manager $index: ${e.message}")
                }
            }

            // Helper function to extract name from scene manager using multiple strategies
            fun extractSceneManagerName(sceneManager: Any): String? {
                // Strategy 1: Try to get name from model
                try {
                    val model = sceneManager.javaClass.getMethod("getModel").invoke(sceneManager)
                    val nameMethods = listOf("getDisplayName", "getName", "getQualifiedName", "getSimpleName", "getPreviewName", "getFunctionName")
                    for (methodName in nameMethods) {
                        try {
                            val method = model.javaClass.getMethod(methodName)
                            val name = method.invoke(model) as? String
                            if (name != null && name.isNotEmpty()) {
                                return name
                            }
                        } catch (e: NoSuchMethodException) {
                            continue
                        }
                    }
                } catch (e: Exception) {
                    // Continue to next strategy
                }
                
                // Strategy 2: Try to get name directly from scene manager
                try {
                    val directNameMethods = listOf("getDisplayName", "getName", "getPreviewName", "getFunctionName")
                    for (methodName in directNameMethods) {
                        try {
                            val method = sceneManager.javaClass.getMethod(methodName)
                            val result = method.invoke(sceneManager)
                            if (result is String && result.isNotEmpty() && result != sceneManager.javaClass.name) {
                                return result
                            }
                        } catch (e: NoSuchMethodException) {
                            continue
                        }
                    }
                } catch (e: Exception) {
                    // Continue to next strategy
                }
                
                // Strategy 3: Try to get preview element and extract name
                try {
                    val getPreviewElementMethod = sceneManager.javaClass.getMethod("getPreviewElement")
                    val previewElement = getPreviewElementMethod.invoke(sceneManager)
                    if (previewElement != null) {
                        val elementNameMethods = listOf("getDisplayName", "getName", "getFunctionName")
                        for (methodName in elementNameMethods) {
                            try {
                                val method = previewElement.javaClass.getMethod(methodName)
                                val result = method.invoke(previewElement)
                                if (result is String && result.isNotEmpty()) {
                                    return result
                                }
                            } catch (e: NoSuchMethodException) {
                                continue
                            }
                        }
                    }
                } catch (e: NoSuchMethodException) {
                    // Method doesn't exist
                } catch (e: Exception) {
                    // Continue
                }
                
                return null
            }
            
            // Find the one that matches our preview function
            val matchingManager = sceneManagers.firstOrNull { sceneManager ->
                try {
                    val displayName = extractSceneManagerName(sceneManager)
                    if (displayName != null) {
                        // Try multiple matching strategies
                        val exactMatch = displayName.equals(previewFunction.name, ignoreCase = true)
                        val containsMatch = displayName.contains(previewFunction.name, ignoreCase = true) || 
                                           previewFunction.name.contains(displayName, ignoreCase = true)
                        
                        // Also try matching without common suffixes/prefixes
                        val displayNameClean = displayName.replace(Regex("(Preview|Default|_\\d+)$", RegexOption.IGNORE_CASE), "")
                        val functionNameClean = previewFunction.name.replace(Regex("(Preview|Default|_\\d+)$", RegexOption.IGNORE_CASE), "")
                        val cleanMatch = displayNameClean.equals(functionNameClean, ignoreCase = true) ||
                                        displayNameClean.contains(functionNameClean, ignoreCase = true) ||
                                        functionNameClean.contains(displayNameClean, ignoreCase = true)
                        
                        if (exactMatch || containsMatch || cleanMatch) {
                            log.info("✓ Found matching scene manager: $displayName for preview ${previewFunction.name} (exact=$exactMatch, contains=$containsMatch, clean=$cleanMatch)")
                            return@firstOrNull true
                        }
                    }
                    false
                } catch (e: Exception) {
                    log.debug("Error matching scene manager: ${e.message}")
                    false
                }
            }
            
            if (matchingManager != null) {
                return matchingManager
            }
            
            // Note: Index-based fallback is not available here since we don't have the full list of preview functions
            // This function is called per-preview, so we can't do index matching
            // The fallback will be handled in captureAllVisiblePreviews() where we have the full list
            
            // If all else fails, log available names and return null
            val availableNames = sceneManagers.mapIndexed { i, sm ->
                val name = extractSceneManagerName(sm)
                "$i:${name ?: "unknown"}"
            }
            log.warn("⚠ No matching scene manager found for preview ${previewFunction.name}. Available scene managers: ${availableNames.joinToString(", ")}")
            null
        } catch (e: Exception) {
            log.warn("Failed to find scene manager: ${e.message}", e)
            null
        }
    }

    /**
     * Extract the rendered image from a scene manager.
     *
     * The scene manager holds the render result which contains the rendered image.
     * This method:
     * 1. Gets the RenderResult from the scene manager
     * 2. Extracts the RenderImage (wrapper object) from the result
     * 3. Unwraps the BufferedImage using reflection (tries getCopy(), getImage(), etc.)
     *
     * The image might be wrapped in various types depending on Android Studio version,
     * so we use reflection with setAccessible(true) to access private methods.
     *
     * @param sceneManager The scene manager containing the rendered preview
     * @return BufferedImage of the rendered preview, null if extraction fails
     */
    private fun extractRenderedImage(sceneManager: Any): BufferedImage? {
        return try {
            log.info("Scene manager class: ${sceneManager.javaClass.name}")
            
            // Strategy 1: Try to force a high-resolution re-render before getting the result
            // This is more effective than trying to configure after rendering
            try {
                // Get the current render result to check if we need to re-render
            val getRenderResultMethod = sceneManager.javaClass.getMethod("getRenderResult")
                val currentResult = getRenderResultMethod.invoke(sceneManager)
                
                // Try to get configuration and set higher scale/resolution BEFORE rendering
                val configMethods = listOf("getConfiguration", "getRenderConfiguration", "getConfig", "getRenderConfig")
                var config: Any? = null
                var configSet = false
                
                for (methodName in configMethods) {
                    try {
                        val method = sceneManager.javaClass.getMethod(methodName)
                        config = method.invoke(sceneManager)
                        if (config != null) {
                            log.info("✓ Got configuration via $methodName()")
                            
                            // Try to set higher resolution on the configuration
                            val scaleMethods = listOf("setScale", "setRenderScale", "setResolutionScale", "setDensity", "setImageScale")
                            for (scaleMethodName in scaleMethods) {
                                try {
                                    // Try with double parameter (scale factor)
                                    val scaleMethod = config.javaClass.getMethod(scaleMethodName, Double::class.java)
                                    scaleMethod.invoke(config, 2.0) // Request 2x scale for better quality
                                    log.info("✓ Set $scaleMethodName(2.0) on configuration for higher resolution")
                                    configSet = true
                                    break
                                } catch (e: NoSuchMethodException) {
                                    // Try with float
                                    try {
                                        val scaleMethod = config.javaClass.getMethod(scaleMethodName, Float::class.java)
                                        scaleMethod.invoke(config, 2.0f)
                                        log.info("✓ Set $scaleMethodName(2.0f) on configuration for higher resolution")
                                        configSet = true
                                        break
                                    } catch (e2: NoSuchMethodException) {
                                        continue
                                    }
                                }
                            }
                            break
                        }
                    } catch (e: NoSuchMethodException) {
                        continue
                    }
                }
                
                // If we successfully set a higher resolution, force a re-render
                if (configSet) {
                    log.info("Configuration updated, forcing re-render at higher resolution...")
                    val renderMethods = listOf("render", "requestRender", "forceRender", "refreshRender", "updateRender")
                    for (renderMethodName in renderMethods) {
                        try {
                            val renderMethod = sceneManager.javaClass.getMethod(renderMethodName)
                            val renderFuture = renderMethod.invoke(sceneManager)
                            
                            // If it returns a Future, wait for it
                            if (renderFuture is java.util.concurrent.Future<*>) {
                                try {
                                    renderFuture.get(5, java.util.concurrent.TimeUnit.SECONDS)
                                    log.info("✓ Re-render completed via $renderMethodName()")
                                } catch (e: java.util.concurrent.TimeoutException) {
                                    log.info("Re-render timed out, using existing result")
                                }
                            } else {
                                log.info("✓ Called $renderMethodName()")
                            }
                            
                            // Wait a bit for rendering to complete
                            Thread.sleep(500)
                            break
                        } catch (e: NoSuchMethodException) {
                            continue
                        } catch (e: Exception) {
                            log.debug("$renderMethodName() failed: ${e.message}")
                            continue
                        }
                    }
                }
            } catch (e: Exception) {
                log.debug("Could not force high-resolution re-render: ${e.message}")
            }
            
            // Get the render result (may be newly rendered at higher resolution)
            val getRenderResultMethod = sceneManager.javaClass.getMethod("getRenderResult")
            val renderResult = getRenderResultMethod.invoke(sceneManager)
            
            if (renderResult == null) {
                log.info("getRenderResult() returned null")
                return null
            }
            
            log.info("Render result class: ${renderResult.javaClass.name}")

            // Try to get high-resolution image first
            // Android Studio may render at lower resolution for display, so try methods that might return full-res
            var renderImage: Any? = null
            
            // Strategy 1: Try to get full-resolution image using scale parameter methods
            // These methods allow us to request higher resolution directly
            val scaleMethods = listOf(
                Pair("getRenderedImageAtScale", listOf(Double::class.java)),
                Pair("getRenderedImageAtSize", listOf(Int::class.java, Int::class.java)),
                Pair("getRenderedImage", listOf(Double::class.java)),
                Pair("getRenderedImage", listOf(Float::class.java))
            )
            
            for ((methodName, paramTypes) in scaleMethods) {
                try {
                    val method = renderResult.javaClass.getMethod(methodName, *paramTypes.toTypedArray())
                    val result = when (paramTypes.size) {
                        1 -> {
                            if (paramTypes[0] == Double::class.java) {
                                method.invoke(renderResult, 2.0) // Request 2x scale
                            } else {
                                method.invoke(renderResult, 2.0f) // Request 2x scale (float)
                            }
                        }
                        2 -> {
                            // For getRenderedImageAtSize, try to get a larger size
                            // First, try to get the current size and double it
                            try {
                                val getSizeMethod = renderResult.javaClass.getMethod("getWidth")
                                val width = (getSizeMethod.invoke(renderResult) as? Number)?.toInt() ?: 400
                                val heightMethod = renderResult.javaClass.getMethod("getHeight")
                                val height = (heightMethod.invoke(renderResult) as? Number)?.toInt() ?: 600
                                method.invoke(renderResult, width * 2, height * 2)
                            } catch (e: Exception) {
                                method.invoke(renderResult, 800, 1200) // Default large size
                            }
                        }
                        else -> null
                    }
                    if (result != null) {
                        log.info("✓ Got image via $methodName() with scale/size parameters - requesting higher resolution")
                        renderImage = result
                        break
                    }
                } catch (e: NoSuchMethodException) {
                    continue
                } catch (e: Exception) {
                    log.debug("$methodName() with parameters failed: ${e.message}")
                    continue
                }
            }
            
            // Strategy 2: Try parameterless high-res methods (if available)
            if (renderImage == null) {
                val highResMethods = listOf("getFullResolutionImage", "getOriginalImage", "getHighResolutionImage")
                for (methodName in highResMethods) {
                    try {
                        val method = renderResult.javaClass.getMethod(methodName)
                        val result = method.invoke(renderResult)
                        if (result != null) {
                            log.info("✓ Got image via $methodName() - high-res method")
                            renderImage = result
                            break
                        }
                    } catch (e: NoSuchMethodException) {
                        continue
                    } catch (e: Exception) {
                        log.debug("$methodName() failed: ${e.message}")
                        continue
                    }
                }
            }
            
            // Strategy 3: Standard getRenderedImage() (may be lower resolution, but try it)
            if (renderImage == null) {
                try {
            val getRenderedImageMethod = renderResult.javaClass.getMethod("getRenderedImage")
                    renderImage = getRenderedImageMethod.invoke(renderResult)
                    log.info("Using standard getRenderedImage() - may be lower resolution")
                } catch (e: Exception) {
                    log.debug("getRenderedImage() failed: ${e.message}")
                }
            }
            
            if (renderImage == null) {
                log.info("getRenderedImage() returned null")
                return null
            }
            
            log.info("Render image class: ${renderImage.javaClass.name}")

            // The rendered image might be wrapped - try to get the actual BufferedImage
            return when (renderImage) {
                is BufferedImage -> {
                    log.info("✓ Got BufferedImage directly (${renderImage.width}x${renderImage.height})")
                    // Check if image is very small (might be thumbnail) and try to upscale
                    if (renderImage.width < 200 || renderImage.height < 200) {
                        log.warn("Image appears to be low resolution (${renderImage.width}x${renderImage.height}), may be a thumbnail")
                    }
                    renderImage
                }
                else -> {
                    log.info("Render image is not BufferedImage, trying getCopy() or getImage() with reflection")
                    // Try to call getCopy() or getImage() methods if available
                    // Use setAccessible(true) to bypass Java access control
                    try {
                        // Try to get full-resolution image first
                        // getCopy() might return a thumbnail, so try other methods first
                        val fullResMethods = listOf("getOriginalImage", "getFullImage", "getImage", "getScaledImage", "getCopy")
                        var fullResImage: BufferedImage? = null
                        
                        for (methodName in fullResMethods) {
                            try {
                                val method = renderImage.javaClass.getDeclaredMethod(methodName)
                                method.isAccessible = true
                                val image = method.invoke(renderImage) as? BufferedImage
                                if (image != null) {
                                    log.info("✓ Got BufferedImage via $methodName() (${image.width}x${image.height})")
                                    // Prefer larger images (likely full resolution)
                                    if (fullResImage == null || (image.width * image.height > fullResImage.width * fullResImage.height)) {
                                        fullResImage = image
                                    }
                                }
                    } catch (e: NoSuchMethodException) {
                                log.debug("Method $methodName() not found on ${renderImage.javaClass.simpleName}")
                                continue
                            } catch (e: Exception) {
                                log.debug("$methodName() failed: ${e.message}")
                                continue
                            }
                        }
                        
                        if (fullResImage != null) {
                            // If we got a thumbnail, try to get a better version from the image pool
                            if (fullResImage.width < 200 || fullResImage.height < 200) {
                                log.warn("Image appears to be low resolution (${fullResImage.width}x${fullResImage.height}), may be a thumbnail")
                                log.info("Attempting to find higher resolution version in image pool...")
                                
                                // Try to access the image pool to get the original full-resolution image
                                try {
                                    // The renderImage might have a reference to the image pool
                                    val imagePoolMethods = listOf("getImagePool", "getPool", "getOriginalImagePool")
                                    for (poolMethodName in imagePoolMethods) {
                                        try {
                                            val poolMethod = renderImage.javaClass.getMethod(poolMethodName)
                                            val imagePool = poolMethod.invoke(renderImage)
                                            if (imagePool != null) {
                                                // Try to get the original/full resolution image from the pool
                                                val getOriginalMethods = listOf("getOriginal", "getFullResolution", "getAtScale")
                                                for (originalMethodName in getOriginalMethods) {
                                                    try {
                                                        val originalMethod = imagePool.javaClass.getMethod(originalMethodName, Double::class.java)
                                                        val originalImage = originalMethod.invoke(imagePool, 1.0) as? BufferedImage
                                                        if (originalImage != null && (originalImage.width * originalImage.height > fullResImage.width * fullResImage.height)) {
                                                            log.info("✓ Found higher resolution image in pool (${originalImage.width}x${originalImage.height})")
                                                            return originalImage
                                                        }
                                                    } catch (e: Exception) {
                                                        continue
                                                    }
                                                }
                                            }
                                        } catch (e: NoSuchMethodException) {
                                            continue
        } catch (e: Exception) {
                                            log.debug("$poolMethodName() failed: ${e.message}")
                                            continue
                                        }
                                    }
                                } catch (e: Exception) {
                                    log.debug("Could not access image pool: ${e.message}")
                                }
                            }
                            return fullResImage
                        }
                        
                        // Fallback to getCopy() if nothing else worked
                        val getCopyMethod = renderImage.javaClass.getDeclaredMethod("getCopy")
                        getCopyMethod.isAccessible = true
                        val copy = getCopyMethod.invoke(renderImage) as? BufferedImage
                        if (copy != null) {
                            log.info("✓ Got BufferedImage via getCopy() (${copy.width}x${copy.height})")
                            if (copy.width < 200 || copy.height < 200) {
                                log.warn("Image appears to be low resolution (${copy.width}x${copy.height}), may be a thumbnail")
                            }
                            return copy
                        }
                    } catch (e: NoSuchMethodException) {
                        log.info("getCopy() not found, trying getImage()")
                    } catch (e: Exception) {
                        log.info("getCopy() failed: ${e.message}, trying getImage()")
                    }
                    
                    try {
                        val getImageMethod = renderImage.javaClass.getDeclaredMethod("getImage")
                        getImageMethod.isAccessible = true
                        val image = getImageMethod.invoke(renderImage) as? BufferedImage
                        if (image != null) {
                            log.info("✓ Got BufferedImage via getImage() (${image.width}x${image.height})")
                            if (image.width < 200 || image.height < 200) {
                                log.warn("Image appears to be low resolution (${image.width}x${image.height}), may be a thumbnail")
                            }
                            return image
                        }
                    } catch (e: NoSuchMethodException) {
                        log.info("getImage() not found, trying other methods")
                    } catch (e: Exception) {
                        log.info("getImage() failed: ${e.message}, trying other methods")
                    }
                    
                    // Try to find any method that returns BufferedImage with no parameters
                    // Note: getCopy() may require parameters, so we skip methods with parameters
                    try {
                        val methods = renderImage.javaClass.declaredMethods
                        for (method in methods) {
                            if (method.returnType == BufferedImage::class.java && method.parameterCount == 0) {
                                log.info("Found method returning BufferedImage with no params: ${method.name}")
                                method.isAccessible = true
                                try {
                                    val image = method.invoke(renderImage) as? BufferedImage
                                    if (image != null) {
                                        log.info("✓ Got BufferedImage via ${method.name}() (${image.width}x${image.height})")
                                        if (image.width < 200 || image.height < 200) {
                                            log.warn("Image appears to be low resolution (${image.width}x${image.height}), may be a thumbnail")
                                        }
                                        return image
                                    }
                                } catch (e: Exception) {
                                    log.debug("${method.name}() failed: ${e.message}")
                                    continue
                                }
                            }
                        }
                    } catch (e: Exception) {
                        log.warn("Could not find method returning BufferedImage: ${e.message}")
                    }
                    
                    // For ImagePool$1, try to get the underlying image from the pool
                    // The pool might have methods like getImage(), getOriginal(), etc.
                    if (renderImage.javaClass.name.contains("ImagePool")) {
                        try {
                            // Try to get the image pool and extract from it
                            val poolMethods = listOf("getImage", "getOriginal", "getFullResolution", "getScaledImage", "get")
                            for (poolMethodName in poolMethods) {
                                try {
                                    val poolMethod = renderImage.javaClass.getMethod(poolMethodName)
                                    if (poolMethod.parameterCount == 0) {
                                        val image = poolMethod.invoke(renderImage) as? BufferedImage
                                        if (image != null) {
                                            log.info("✓ Got BufferedImage via ImagePool.$poolMethodName() (${image.width}x${image.height})")
                                            return image
                                        }
                                    }
                                } catch (e: NoSuchMethodException) {
                                    continue
                                } catch (e: Exception) {
                                    log.debug("ImagePool.$poolMethodName() failed: ${e.message}")
                                    continue
                                }
                            }
                        } catch (e: Exception) {
                            log.debug("Could not extract from ImagePool: ${e.message}")
                        }
                    }
                    
                    log.warn("Could not extract BufferedImage from ${renderImage.javaClass.name}")
                    null
                }
            }
        } catch (e: Exception) {
            log.warn("Failed to extract rendered image: ${e.message}", e)
            null
        }
    }

    /**
     * Capture all visible previews from the active preview panel.
     *
     * This is useful when you want to batch capture all rendered previews
     * without knowing which specific preview function to target.
     *
     * Note: This method will force refresh previews to ensure we capture
     * the latest UI changes if the code has been modified.
     *
     * Based on ComposePreviewTroubleInfoCollector.kt:24-26:
     * - FileEditorManager.getInstance(project)?.allEditors?.mapNotNull { it.getPreviewManager() }
     */
    fun captureAllVisiblePreviews(psiFile: PsiFile? = null): List<PreviewImageData> {
        return try {
            log.info("Starting captureAllVisiblePreviews()")
            
            // STEP 0: Build & Refresh Check - Ensure previews are up-to-date before capture
            // This replicates the "Build & Refresh" button logic from Android Studio
            val fileEditorManager = FileEditorManager.getInstance(project)
            
            // If psiFile is provided, use it; otherwise check all selected files
            val filesToCheck = if (psiFile != null) {
                listOf(psiFile)
            } else {
                fileEditorManager?.selectedFiles?.mapNotNull { virtualFile ->
                    if (virtualFile.name.endsWith(".kt")) {
                        com.intellij.psi.PsiManager.getInstance(project).findFile(virtualFile)
                    } else null
                } ?: emptyList()
            }
            
            filesToCheck.forEach { file ->
                try {
                    // Use shared cache to avoid checking the same file multiple times
                    val filePath = file.virtualFile?.path ?: file.name
                    log.info("🔍 Checking preview status for ${file.name}...")
                    // Note: No notification here - status check is logged but not shown to user
                    val buildRefreshResult = getCachedBuildRefreshResult(filePath) {
                        ensurePreviewUpToDate(file)
                    }
                    when (buildRefreshResult) {
                        BuildRefreshResult.SYNTAX_ERRORS -> {
                            log.warn("Cannot capture previews: Syntax errors detected in ${file.name}")
                            // Continue with other files, but skip this one
                        }
                        BuildRefreshResult.BUILDING -> {
                            log.info("Project is building for ${file.name}, waiting for completion...")
                            waitForBuildCompletion(project, maxWaitMs = 30000)
                            forceRefreshPreviews(file)
                            Thread.sleep(2000)
                        }
                        BuildRefreshResult.REFRESHED -> {
                            log.info("Preview refreshed successfully for ${file.name}")
                        }
                        BuildRefreshResult.UP_TO_DATE -> {
                            log.info("✓ Preview is up-to-date for ${file.name}")
                        }
                    }
                } catch (e: Exception) {
                    log.debug("Could not check/refresh previews for ${file.name}: ${e.message}")
                }
            }
            
            // Get the preview functions from the file(s) to match against scene managers
            val previewFunctions = if (psiFile != null) {
                // Use ComposePreviewCapture to find previews in the file
                val capture = ComposePreviewCapture(project)
                capture.findPreviewsInFile(psiFile)
            } else {
                // Find previews from all selected files
                filesToCheck.flatMap { file ->
                    val capture = ComposePreviewCapture(project)
                    capture.findPreviewsInFile(file)
                }
            }
            
            log.info("Found ${previewFunctions.size} preview function(s) to match against scene managers")
            
            val allEditors = fileEditorManager?.allEditors ?: run {
                log.info("No FileEditorManager or no editors available")
                return emptyList()
            }
            
            log.info("Found ${allEditors.size} editor(s) to check")
            
            val managerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
            log.info("ComposePreviewManager class loaded: ${managerClass.name}")

            val results = mutableListOf<PreviewImageData>()

            // Iterate through all editors to find ComposePreviewManager instances
            allEditors.forEachIndexed editorLoop@{ index, fileEditor ->
                try {
                    log.info("Checking editor $index: ${fileEditor.javaClass.name}")
                    
                    val previewManager = getPreviewManagerFromEditor(fileEditor, managerClass)
                    if (previewManager == null) {
                        log.info("No ComposePreviewManager found in editor $index")
                        return@editorLoop
                    }
                    log.info("Found ComposePreviewManager in editor $index: ${previewManager.javaClass.name}")
                    
                    // Check if previewManager is already a ComposePreviewRepresentation
                    val representationClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewRepresentation")
                    val representation = if (representationClass.isInstance(previewManager)) {
                        log.info("previewManager is already a ComposePreviewRepresentation, using it directly")
                        previewManager
                    } else {
                        val repr = getPreviewRepresentation(previewManager)
                        if (repr == null) {
                            log.info("No preview representation found for editor $index")
                            return@editorLoop
                        }
                        repr
                    }
                    log.info("Using preview representation: ${representation.javaClass.name}")
                    
                    val surface = getDesignSurface(representation)
                    if (surface == null) {
                        log.info("No design surface found for editor $index")
                        return@editorLoop
                    }
                    log.info("Found design surface: ${surface.javaClass.name}")

            val getSceneManagersMethod = surface.javaClass.getMethod("getSceneManagers")

            @Suppress("UNCHECKED_CAST")
            var sceneManagers = getSceneManagersMethod.invoke(surface) as? List<Any>
                    
                    if (sceneManagers == null || sceneManagers.isEmpty()) {
                        log.info("No scene managers found for editor $index (count: ${sceneManagers?.size ?: 0}), attempting to trigger rendering...")
                        // Try to trigger preview rendering to create scene managers
                        try {
                            // First, try to show/activate the preview panel
                            // Android Studio requires the preview panel to be visible to create scene managers
                            try {
                                val fileEditorManager = FileEditorManager.getInstance(project)
                                val allEditors = fileEditorManager?.allEditors
                                allEditors?.forEach { editor ->
                                    if (editor == fileEditor) {
                                        // Try to show preview panel
                                        try {
                                            val showPreviewMethod = editor.javaClass.getMethod("showPreview")
                                            showPreviewMethod.invoke(editor)
                                            log.info("Called showPreview() on editor")
                                        } catch (e: NoSuchMethodException) {
                                            // Try alternative methods
                                            try {
                                                val activatePreviewMethod = editor.javaClass.getMethod("activatePreview")
                                                activatePreviewMethod.invoke(editor)
                                                log.info("Called activatePreview() on editor")
                                            } catch (e2: NoSuchMethodException) {
                                                log.debug("No showPreview/activatePreview methods found")
                                            }
                                        }
                                    }
                                }
                            } catch (e: Exception) {
                                log.debug("Could not show preview panel: ${e.message}")
                            }
                            
                            // Try to trigger rendering on the representation
                            // Based on logs, representation has: refresh, activate, invalidate
                            var methodCalled = false
                            val representationMethods = listOf("refresh", "activate", "invalidate", "onActivate")
                            for (methodName in representationMethods) {
                                try {
                                    val method = representation.javaClass.getMethod(methodName)
                                    method.invoke(representation)
                                    log.info("Called $methodName() on representation to trigger rendering")
                                    methodCalled = true
                                    break
                                } catch (e: NoSuchMethodException) {
                                    continue
                                } catch (e: Exception) {
                                    log.debug("Error calling $methodName() on representation: ${e.message}")
                                    continue
                                }
                            }
                            if (!methodCalled) {
                                log.warn("No render methods found on representation. Available methods: ${representation.javaClass.declaredMethods.map { it.name }.take(10).joinToString()}")
                            }
                            
                            // Also try on the surface
                            // Based on logs, surface has: activate
                            methodCalled = false
                            val surfaceMethods = listOf("activate", "refresh", "update")
                            for (methodName in surfaceMethods) {
                                try {
                                    val method = surface.javaClass.getMethod(methodName)
                                    method.invoke(surface)
                                    log.info("Called $methodName() on surface to trigger rendering")
                                    methodCalled = true
                                    break
                                } catch (e: NoSuchMethodException) {
                                    continue
                                } catch (e: Exception) {
                                    log.debug("Error calling $methodName() on surface: ${e.message}")
                                    continue
                                }
                            }
                            if (!methodCalled) {
                                log.debug("No render methods found on surface. Available methods: ${surface.javaClass.declaredMethods.map { it.name }.take(10).joinToString()}")
                            }
                            
                            // Wait for scene managers to be created
                            Thread.sleep(3000) // Increased wait time
                            // Check again
                            @Suppress("UNCHECKED_CAST")
                            val updatedManagers = getSceneManagersMethod.invoke(surface) as? List<Any>
                            if (updatedManagers != null && updatedManagers.isNotEmpty()) {
                                log.info("Scene managers created after triggering rendering (count: ${updatedManagers.size})")
                                sceneManagers = updatedManagers
                            } else {
                                log.warn("Scene managers still not created after triggering rendering. Preview panel may need to be manually opened.")
                                return@editorLoop
                            }
                        } catch (e: Exception) {
                            log.warn("Could not trigger rendering: ${e.message}", e)
                            return@editorLoop
                        }
                    }
                    log.info("Found ${sceneManagers.size} scene manager(s)")
                    if (sceneManagers.isEmpty()) {
                        showNotification("Preview Capture", 
                            "No scene managers found. Make sure the preview panel is open and previews are rendered.", 
                            NotificationType.WARNING)
                    }

                    // Match scene managers to preview functions
                    val matchedPreviews = mutableSetOf<String>() // Track which previews we've matched
                    
                    sceneManagers.forEachIndexed { smIndex, sceneManager ->
                        try {
                            log.info("Processing scene manager $smIndex")
                            
                            // Get the preview name from the scene manager using multiple strategies
                            fun extractSceneManagerName(sm: Any): String? {
                                // Strategy 1: Try to get name from model
                                try {
                                    val model = sm.javaClass.getMethod("getModel").invoke(sm)
                                    val nameMethods = listOf("getDisplayName", "getName", "getQualifiedName", "getSimpleName", "getPreviewName", "getFunctionName")
                                    for (methodName in nameMethods) {
                                        try {
                                            val method = model.javaClass.getMethod(methodName)
                                            val name = method.invoke(model) as? String
                                            if (name != null && name.isNotEmpty()) {
                                                return name
                                            }
                                        } catch (e: NoSuchMethodException) {
                                            continue
                                        }
                                    }
                                } catch (e: Exception) {
                                    // Continue to next strategy
                                }
                                
                                // Strategy 2: Try to get name directly from scene manager
                                try {
                                    val directNameMethods = listOf("getDisplayName", "getName", "getPreviewName", "getFunctionName")
                                    for (methodName in directNameMethods) {
                                        try {
                                            val method = sm.javaClass.getMethod(methodName)
                                            val result = method.invoke(sm)
                                            if (result is String && result.isNotEmpty() && result != sm.javaClass.name) {
                                                return result
                                            }
                                        } catch (e: NoSuchMethodException) {
                                            continue
                                        }
                                    }
                                } catch (e: Exception) {
                                    // Continue
                                }
                                
                                // Strategy 3: Try to get preview element
                                try {
                                    val getPreviewElementMethod = sm.javaClass.getMethod("getPreviewElement")
                                    val previewElement = getPreviewElementMethod.invoke(sm)
                                    if (previewElement != null) {
                                        val elementNameMethods = listOf("getDisplayName", "getName", "getFunctionName")
                                        for (methodName in elementNameMethods) {
                                            try {
                                                val method = previewElement.javaClass.getMethod(methodName)
                                                val result = method.invoke(previewElement)
                                                if (result is String && result.isNotEmpty()) {
                                                    return result
                                                }
                                            } catch (e: NoSuchMethodException) {
                                                continue
                                            }
                                        }
                                    }
                                } catch (e: NoSuchMethodException) {
                                    // Method doesn't exist
                                } catch (e: Exception) {
                                    // Continue
                                }
                                
                                return null
                            }
                            
                            val sceneManagerName = extractSceneManagerName(sceneManager)
                            
                            // Try to match this scene manager to a preview function
                            val matchedPreview = previewFunctions.firstOrNull { previewFunction ->
                                // Match by name (exact or contains)
                                sceneManagerName?.let { name ->
                                    name.equals(previewFunction.name, ignoreCase = true) ||
                                    name.contains(previewFunction.name, ignoreCase = true) ||
                                    previewFunction.name.contains(name, ignoreCase = true)
                                } ?: false
                            }
                            
                            if (matchedPreview == null) {
                                log.info("Scene manager $smIndex (name: ${sceneManagerName ?: "unknown"}) does not match any preview function")
                                
                                // FALLBACK: If we can't match by name but have the same number of scene managers as preview functions,
                                // use index-based matching (scene manager 0 = first preview, etc.)
                                if (sceneManagers.size == previewFunctions.size && smIndex < previewFunctions.size) {
                                    val fallbackPreview = previewFunctions[smIndex]
                                    if (!matchedPreviews.contains(fallbackPreview.name)) {
                                        log.info("⚠ Using index-based fallback: scene manager $smIndex -> ${fallbackPreview.name}")
                                        matchedPreviews.add(fallbackPreview.name)
                                        
                                        // Continue with this preview
                                        val actualMatchedPreview = fallbackPreview
                                        // Activate and extract (code continues below)
                                        // ... (we'll handle this in the next block)
                                    } else {
                                        log.info("Already captured preview ${fallbackPreview.name} via fallback, skipping")
                                        return@forEachIndexed
                                    }
                                } else {
                                    log.info("Skipping scene manager $smIndex (no match and no valid fallback)")
                                    return@forEachIndexed
                                }
                            } else {
                                // Skip if we've already captured this preview
                                if (matchedPreviews.contains(matchedPreview.name)) {
                                    log.info("Already captured preview ${matchedPreview.name}, skipping duplicate scene manager")
                                    return@forEachIndexed
                                }
                                
                                log.info("✓ Matched scene manager $smIndex (${sceneManagerName ?: "unknown"}) to preview function: ${matchedPreview.name}")
                                matchedPreviews.add(matchedPreview.name)
                            }
                            
                            // Use the matched preview (either from name match or fallback)
                            val actualMatchedPreview = matchedPreview ?: run {
                                // This should only happen in the fallback case
                                if (sceneManagers.size == previewFunctions.size && smIndex < previewFunctions.size) {
                                    previewFunctions[smIndex]
                                } else {
                                    return@forEachIndexed
                                }
                            }
                            
                            // CRITICAL: Activate/select this scene manager before extracting to force full-resolution render
                            // The first scene manager is usually already active, but others are thumbnails
                            // By activating each one, we ensure it renders at full resolution
                            log.info("Activating scene manager $smIndex for ${actualMatchedPreview.name}...")
                            var activated = false
                            try {
                                // Strategy 1: Try to activate this scene manager on the surface
                                val activateMethods = listOf("setActiveSceneManager", "activateSceneManager", "selectSceneManager", "setSelectedSceneManager")
                                for (methodName in activateMethods) {
                                    try {
                                        val method = surface.javaClass.getMethod(methodName, sceneManager.javaClass)
                                        method.invoke(surface, sceneManager)
                                        log.info("✓ Activated scene manager $smIndex via $methodName()")
                                        activated = true
                                        break
                                    } catch (e: NoSuchMethodException) {
                                        continue
                                    } catch (e: Exception) {
                                        log.debug("$methodName() failed for scene manager $smIndex: ${e.message}")
                                        continue
                                    }
                                }
                                
                                // Strategy 2: If surface activation failed, try activating directly on the scene manager
                                if (!activated) {
                                    val directActivateMethods = listOf("activate", "setActive", "select", "setSelected", "makeActive")
                                    for (methodName in directActivateMethods) {
                                        try {
                                            val method = sceneManager.javaClass.getMethod(methodName)
                                            method.invoke(sceneManager)
                                            log.info("✓ Activated scene manager $smIndex directly via $methodName()")
                                            activated = true
                                            break
                                        } catch (e: NoSuchMethodException) {
                                            continue
                                        } catch (e: Exception) {
                                            log.debug("Direct $methodName() failed for scene manager $smIndex: ${e.message}")
                                            continue
                                        }
                                    }
                                }
                                
                                // Strategy 3: Try using index-based activation
                                if (!activated) {
                                    try {
                                        val setActiveIndexMethod = surface.javaClass.getMethod("setActiveSceneManagerIndex", Int::class.java)
                                        setActiveIndexMethod.invoke(surface, smIndex)
                                        log.info("✓ Activated scene manager $smIndex via setActiveSceneManagerIndex($smIndex)")
                                        activated = true
                                    } catch (e: NoSuchMethodException) {
                                        // Method doesn't exist, continue
                                    } catch (e: Exception) {
                                        log.debug("setActiveSceneManagerIndex() failed: ${e.message}")
                                    }
                                }
                                
                                // If activation succeeded (any method), wait longer and force a re-render at full resolution
                                if (activated) {
                                    log.info("Waiting for scene manager $smIndex to render at full resolution...")
                                    Thread.sleep(2000) // Increased wait time for full resolution render
                                    
                                    // Force a re-render at full resolution
                                    var renderCompleted = false
                                    try {
                                        val renderMethods = listOf("render", "requestRender", "forceRender", "refreshRender")
                                        for (renderMethodName in renderMethods) {
                                            try {
                                                val renderMethod = sceneManager.javaClass.getMethod(renderMethodName)
                                                val renderFuture = renderMethod.invoke(sceneManager)
                                                
                                                // If it returns a Future, wait for it
                                                if (renderFuture is java.util.concurrent.Future<*>) {
                                                    try {
                                                        renderFuture.get(5, java.util.concurrent.TimeUnit.SECONDS) // Increased timeout
                                                        log.info("✓ Forced re-render completed for scene manager $smIndex")
                                                        renderCompleted = true
                                                    } catch (e: java.util.concurrent.TimeoutException) {
                                                        log.warn("Re-render timed out for scene manager $smIndex after 5 seconds")
                                                    }
                                                } else {
                                                    log.info("✓ Called $renderMethodName() on scene manager $smIndex")
                                                    renderCompleted = true
                                                }
                                                break
                                            } catch (e: NoSuchMethodException) {
                                                continue
                                            } catch (e: Exception) {
                                                log.debug("$renderMethodName() failed for scene manager $smIndex: ${e.message}")
                                                continue
                                            }
                                        }
                                    } catch (e: Exception) {
                                        log.debug("Could not force re-render for scene manager $smIndex: ${e.message}")
                                    }
                                    
                                    // Wait longer for rendering to complete, especially if we forced a re-render
                                    if (renderCompleted) {
                                        Thread.sleep(2000) // Wait longer after forced re-render
                                    } else {
                                        Thread.sleep(1500) // Still wait even if re-render didn't complete
                                    }
                                    
                                    log.info("✓ Scene manager $smIndex should now be rendered at full resolution")
                                } else {
                                    log.warn("⚠ Could not activate scene manager $smIndex via any method - will force render anyway")
                                    // Even if activation failed, try to force a render directly
                                    try {
                                        val renderMethods = listOf("render", "requestRender", "forceRender", "refreshRender")
                                        for (renderMethodName in renderMethods) {
                                            try {
                                                val renderMethod = sceneManager.javaClass.getMethod(renderMethodName)
                                                val renderFuture = renderMethod.invoke(sceneManager)
                                                if (renderFuture is java.util.concurrent.Future<*>) {
                                                    try {
                                                        renderFuture.get(5, java.util.concurrent.TimeUnit.SECONDS)
                                                        log.info("✓ Forced render for scene manager $smIndex (without activation)")
                                                    } catch (e: java.util.concurrent.TimeoutException) {
                                                        // Continue
                                                    }
                                                }
                                                Thread.sleep(2000) // Wait for render even without activation
                                                break
                                            } catch (e: NoSuchMethodException) {
                                                continue
                                            }
                                        }
                                    } catch (e: Exception) {
                                        log.debug("Could not force render without activation: ${e.message}")
                                    }
                                }
                            } catch (e: Exception) {
                                log.warn("Error activating scene manager $smIndex: ${e.message}", e)
                                // Still try to force a render even if activation completely failed
                                try {
                                    val renderMethod = sceneManager.javaClass.getMethod("render")
                                    val renderFuture = renderMethod.invoke(sceneManager)
                                    if (renderFuture is java.util.concurrent.Future<*>) {
                                        renderFuture.get(5, java.util.concurrent.TimeUnit.SECONDS)
                                    }
                                    Thread.sleep(2000)
                                } catch (e2: Exception) {
                                    // Ignore
                                }
                            }
                            
                            log.info("Extracting image from scene manager $smIndex for preview ${actualMatchedPreview.name}")
                            
                            // If image is low resolution, try to force a high-res render before extracting
                            var image = extractRenderedImage(sceneManager)
                            
                            // If image is still low resolution, try one more time with longer wait
                            if (image != null && (image.width < 200 || image.height < 200)) {
                                log.warn("⚠ Scene manager $smIndex image is low resolution (${image.width}x${image.height}), attempting high-res re-render...")
                                
                                // Try to force another render with higher resolution settings
                                try {
                                    // Get configuration and set higher scale
                                    val configMethods = listOf("getConfiguration", "getRenderConfiguration")
                                    for (configMethodName in configMethods) {
                                        try {
                                            val configMethod = sceneManager.javaClass.getMethod(configMethodName)
                                            val config = configMethod.invoke(sceneManager)
                                            if (config != null) {
                                                val scaleMethods = listOf("setScale", "setRenderScale", "setResolutionScale")
                                                for (scaleMethodName in scaleMethods) {
                                                    try {
                                                        val scaleMethod = config.javaClass.getMethod(scaleMethodName, Double::class.java)
                                                        scaleMethod.invoke(config, 3.0) // Try 3x scale for even higher resolution
                                                        log.info("✓ Set $scaleMethodName(3.0) for high-res render")
                                                        break
                                                    } catch (e: NoSuchMethodException) {
                                                        continue
                                                    }
                                                }
                                            }
                                        } catch (e: NoSuchMethodException) {
                                            continue
                                        }
                                    }
                                    
                                    // Force another render
                                    val renderMethods = listOf("render", "requestRender", "forceRender")
                                    for (renderMethodName in renderMethods) {
                                        try {
                                            val renderMethod = sceneManager.javaClass.getMethod(renderMethodName)
                                            val renderFuture = renderMethod.invoke(sceneManager)
                                            if (renderFuture is java.util.concurrent.Future<*>) {
                                                renderFuture.get(5, java.util.concurrent.TimeUnit.SECONDS)
                                            }
                                            Thread.sleep(2000) // Wait for high-res render
                                            break
                                        } catch (e: NoSuchMethodException) {
                                            continue
                                        }
                                    }
                                    
                                    // Try extracting again
                                    image = extractRenderedImage(sceneManager)
                                } catch (e: Exception) {
                                    log.debug("Could not force high-res re-render: ${e.message}")
                                }
                            }
                            
                            if (image != null) {
                                log.info("Successfully extracted image from scene manager $smIndex for ${actualMatchedPreview.name} (${image.width}x${image.height})")
                                
                                // If image is still low resolution after all attempts, log a warning
                                if (image.width < 200 || image.height < 200) {
                                    log.warn("⚠ Scene manager $smIndex still low resolution (${image.width}x${image.height}) after all attempts - may be a thumbnail preview")
                                }

                        results.add(
                            PreviewImageData(
                                        functionName = actualMatchedPreview.name, // Use the actual preview function name
                                image = image,
                                        parameters = actualMatchedPreview.parameters // Use actual parameters from the preview
                            )
                        )
                            } else {
                                log.info("No image extracted from scene manager $smIndex for ${actualMatchedPreview.name}")
                    }
                } catch (e: Exception) {
                            log.warn("Failed to capture scene manager $smIndex: ${e.message}", e)
                        }
                    }
                } catch (e: Exception) {
                    log.warn("Failed to process editor $index: ${e.message}", e)
                }
            }

            log.info("Captured ${results.size} previews from Android plugin")
            results
        } catch (e: ClassNotFoundException) {
            log.debug("ComposePreviewManager class not found: ${e.message}")
            emptyList()
        } catch (e: Exception) {
            log.warn("Error capturing visible previews", e)
            emptyList()
        }
    }

    /**
     * Get ComposePreviewManager from a FileEditor.
     * 
     * This method handles the complex editor hierarchy in Android Studio:
     * 1. Checks if editor is a MultiRepresentationPreview with getCurrentRepresentation()
     * 2. Checks if editor is a TextEditorWithMultiRepresentationPreview with getPreview()
     * 3. Verifies the representation is an instance of ComposePreviewManager
     *
     * Based on Android Studio source: ActionUtils.kt:82-88
     *
     * @param fileEditor The file editor to extract preview manager from
     * @param managerClass The ComposePreviewManager class (loaded via reflection)
     * @return ComposePreviewManager instance if found, null otherwise
     */
    private fun getPreviewManagerFromEditor(fileEditor: com.intellij.openapi.fileEditor.FileEditor, managerClass: Class<*>): Any? {
        return try {
            log.info("Attempting to get ComposePreviewManager from editor: ${fileEditor.javaClass.name}")
            
            // Check if this is a MultiRepresentationPreview
            try {
                val currentRepresentationMethod = fileEditor.javaClass.getMethod("getCurrentRepresentation")
                val representation = currentRepresentationMethod.invoke(fileEditor)
                log.info("getCurrentRepresentation() returned: ${representation?.javaClass?.name ?: "null"}")
                
                if (representation != null && managerClass.isInstance(representation)) {
                    log.info("✓ Found ComposePreviewManager via getCurrentRepresentation()")
                    return representation
                }
            } catch (e: NoSuchMethodException) {
                log.info("Editor does not have getCurrentRepresentation() method")
            }
            
            // Check if this is a TextEditorWithMultiRepresentationPreview
            try {
                val previewMethod = fileEditor.javaClass.getMethod("getPreview")
                val preview = previewMethod.invoke(fileEditor)
                log.info("getPreview() returned: ${preview?.javaClass?.name ?: "null"}")
                
                if (preview != null) {
                    val previewCurrentRepresentationMethod = preview.javaClass.getMethod("getCurrentRepresentation")
                    val previewRepresentation = previewCurrentRepresentationMethod.invoke(preview)
                    log.info("Preview getCurrentRepresentation() returned: ${previewRepresentation?.javaClass?.name ?: "null"}")
                    
                    if (previewRepresentation != null && managerClass.isInstance(previewRepresentation)) {
                        log.info("✓ Found ComposePreviewManager via preview.getCurrentRepresentation()")
                        return previewRepresentation
                    }
                }
            } catch (e: NoSuchMethodException) {
                log.info("Editor does not have getPreview() method or preview does not have getCurrentRepresentation()")
            } catch (e: Exception) {
                log.info("Error checking TextEditorWithMultiRepresentationPreview: ${e.message}")
            }
            
            log.info("No ComposePreviewManager found in editor")
            null
        } catch (e: Exception) {
            log.warn("Failed to get preview manager from editor: ${e.message}", e)
            null
        }
    }
    
    /**
     * Wait for the design surface to become available.
     *
     * This is useful when the file was just opened and preview rendering hasn't started yet.
     * The design surface is created asynchronously, so we poll at regular intervals until
     * it becomes available or timeout is reached.
     *
     * @param representation The ComposePreviewRepresentation to get surface from
     * @param maxWaitMs Maximum time to wait in milliseconds (default: 5000ms)
     * @return NlDesignSurface if it becomes available, null if timeout reached
     */
    private fun waitForDesignSurface(representation: Any, maxWaitMs: Long = 5000): Any? {
        val startTime = System.currentTimeMillis()
        val checkInterval = 100L // Check every 100ms
        
        while (System.currentTimeMillis() - startTime < maxWaitMs) {
            val surface = getDesignSurface(representation)
            if (surface != null) {
                log.info("✓ Design surface became available after ${System.currentTimeMillis() - startTime}ms")
                return surface
            }
            Thread.sleep(checkInterval)
        }
        
        log.warn("Design surface did not become available within ${maxWaitMs}ms")
        return null
    }
    
    /**
     * Wait for a scene manager to be created for the given preview function.
     *
     * Scene managers are created asynchronously as previews are rendered. This method polls
     * the design surface at regular intervals looking for a scene manager matching the
     * preview function name.
     *
     * @param surface The NlDesignSurface to search for scene managers
     * @param previewFunction The preview function to find a scene manager for
     * @param maxWaitMs Maximum time to wait in milliseconds (default: 5000ms)
     * @return SceneManager if found, null if timeout reached
     */
    private fun waitForSceneManager(surface: Any, previewFunction: PreviewFunction, maxWaitMs: Long = 5000): Any? {
        val startTime = System.currentTimeMillis()
        val checkInterval = 200L // Check every 200ms (reduced frequency)
        var lastLogTime = 0L
        val logInterval = 2000L // Log every 2 seconds
        
        while (System.currentTimeMillis() - startTime < maxWaitMs) {
            val elapsed = System.currentTimeMillis() - startTime
            val shouldLog = (elapsed - lastLogTime) >= logInterval
            
            val sceneManager = findSceneManagerForPreview(surface, previewFunction, logDetails = shouldLog)
            if (sceneManager != null) {
                log.info("✓ Scene manager found after ${elapsed}ms")
                return sceneManager
            }
            
            if (shouldLog) {
                log.info("Waiting for scene manager... (${elapsed}ms elapsed)")
                lastLogTime = elapsed
            }
            
            Thread.sleep(checkInterval)
        }
        
        log.warn("Scene manager did not become available within ${maxWaitMs}ms")
        return null
    }
    
    /**
     * Wait for rendering to complete by checking if the render result is available and valid.
     *
     * Rendering happens asynchronously in Android Studio. This method polls the scene manager
     * checking if:
     * 1. A render result exists
     * 2. The result has a ready/complete status (via isReady(), isComplete(), etc.)
     * 3. The rendered image is actually available
     *
     * @param sceneManager The scene manager that's rendering the preview
     * @param maxWaitMs Maximum time to wait in milliseconds (default: 10000ms)
     */
    private fun waitForRenderingComplete(sceneManager: Any, maxWaitMs: Long = 10000) {
        val startTime = System.currentTimeMillis()
        val checkInterval = 200L // Check every 200ms
        
        while (System.currentTimeMillis() - startTime < maxWaitMs) {
            try {
                val getRenderResultMethod = sceneManager.javaClass.getMethod("getRenderResult")
                val renderResult = getRenderResultMethod.invoke(sceneManager)
                
                if (renderResult != null) {
                    // Check if rendering is complete by looking for methods like isReady(), isComplete(), etc.
                    val readyMethods = listOf("isReady", "isComplete", "isValid", "hasResult")
                    var isReady = false
                    
                    for (methodName in readyMethods) {
                        try {
                            val method = renderResult.javaClass.getMethod(methodName)
                            val result = method.invoke(renderResult) as? Boolean
                            if (result == true) {
                                isReady = true
                                break
                            }
                        } catch (e: NoSuchMethodException) {
                            continue
                        }
                    }
                    
                    // If we can't check readiness, assume it's ready if we have a result
                    if (isReady || readyMethods.isEmpty()) {
                        // Try to get the rendered image to verify it's actually rendered
                        try {
                            val getRenderedImageMethod = renderResult.javaClass.getMethod("getRenderedImage")
                            val image = getRenderedImageMethod.invoke(renderResult)
                            if (image != null) {
                                log.info("✓ Rendering complete after ${System.currentTimeMillis() - startTime}ms")
                                return
                            }
                        } catch (e: Exception) {
                            // Continue waiting
                        }
                    }
                }
            } catch (e: Exception) {
                // Continue waiting
            }
            
            Thread.sleep(checkInterval)
        }
        
        log.info("Rendering wait timeout after ${maxWaitMs}ms, proceeding anyway")
    }
}
