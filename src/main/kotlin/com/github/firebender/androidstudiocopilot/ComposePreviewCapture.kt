package com.github.firebender.androidstudiocopilot

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.jetbrains.kotlin.psi.KtNamedFunction
import java.awt.Graphics2D
import java.awt.image.BufferedImage
import javax.swing.JComponent

/**
 * Handles capturing Compose Preview images
 *
 * This uses multiple strategies to capture preview images:
 * 1. Try to use Android Studio's preview rendering APIs directly
 * 2. Fall back to screenshot-based capture from visible preview panels
 * 3. Final fallback to enhanced placeholder with preview metadata
 *
 * Note: The Android plugin classes are only available when the org.jetbrains.android
 * and com.android.tools.design plugins are loaded. This code gracefully falls back
 * to placeholders when those plugins aren't available.
 */
class ComposePreviewCapture(private val project: Project) {
    private val log = logger<ComposePreviewCapture>()

    /**
     * Find all preview functions in a Kotlin file
     */
    fun findPreviewsInFile(psiFile: PsiFile?): List<PreviewFunction> {
        return ApplicationManager.getApplication().runReadAction<List<PreviewFunction>> {
            val previews = mutableListOf<PreviewFunction>()

            // Find all functions with @Preview annotation
            PsiTreeUtil.findChildrenOfType(psiFile, KtNamedFunction::class.java).forEach { function ->
                if (hasPreviewAnnotation(function) && hasComposableAnnotation(function)) {
                    val params = extractPreviewParameters(function)
                    previews.add(
                        PreviewFunction(
                            name = function.name ?: "Unknown",
                            psiElement = function,
                            parameters = params
                        )
                    )
                }
            }

            previews
        }
    }

    /**
     * Check if function has @Preview annotation
     */
    private fun hasPreviewAnnotation(function: KtNamedFunction): Boolean {
        return function.annotationEntries.any { annotation ->
            val fqName = annotation.shortName?.asString()
            fqName == "Preview" || annotation.typeReference?.text?.contains("Preview") == true
        }
    }

    /**
     * Check if function has @Composable annotation
     */
    private fun hasComposableAnnotation(function: KtNamedFunction): Boolean {
        return function.annotationEntries.any { annotation ->
            val fqName = annotation.shortName?.asString()
            fqName == "Composable" || annotation.typeReference?.text?.contains("Composable") == true
        }
    }

    /**
     * Extract preview parameters from annotation
     */
    private fun extractPreviewParameters(function: KtNamedFunction): PreviewParameters {
        val previewAnnotation = function.annotationEntries.find { annotation ->
            annotation.shortName?.asString() == "Preview"
        }

        // Default parameters
        var name: String? = null
        var widthDp = -1
        var heightDp = -1
        var showSystemUi = false
        var showBackground = false
        var fontScale = 1f
        var uiMode = 0
        var device = ""

        // Extract annotation values
        previewAnnotation?.valueArguments?.forEach { arg ->
            val paramName = arg.getArgumentName()?.asName?.asString()
            val value = arg.getArgumentExpression()?.text

            when (paramName) {
                "name" -> name = value?.trim('"')
                "widthDp" -> widthDp = value?.toIntOrNull() ?: -1
                "heightDp" -> heightDp = value?.toIntOrNull() ?: -1
                "showSystemUi" -> showSystemUi = value?.toBoolean() ?: false
                "showBackground" -> showBackground = value?.toBoolean() ?: false
                "fontScale" -> fontScale = value?.toFloatOrNull() ?: 1f
                "uiMode" -> uiMode = value?.toIntOrNull() ?: 0
                "device" -> device = value?.trim('"') ?: ""
            }
        }

        return PreviewParameters(
            name = name,
            widthDp = widthDp,
            heightDp = heightDp,
            showSystemUi = showSystemUi,
            showBackground = showBackground,
            fontScale = fontScale,
            uiMode = uiMode,
            device = device
        )
    }

    /**
     * Capture a preview as an image using multiple strategies
     *
     * Strategy 1: Try to use Android Studio's Compose preview APIs directly (if available)
     * Strategy 2: Capture from visible preview panel using screenshot
     * Strategy 3: Create enhanced placeholder with preview metadata
     */
    fun capturePreviewImage(previewFunction: PreviewFunction): BufferedImage? {
        return try {
            log.info("Attempting to capture preview for: ${previewFunction.name}")
            // Only use Android Studio preview APIs (requires Android plugin)
            val capturedImage = tryCaptureViaPreviewAPI(previewFunction)
            if (capturedImage != null) {
                log.info("Successfully captured preview for: ${previewFunction.name}")
                capturedImage
            } else {
                log.warn("Android plugin capture returned null for: ${previewFunction.name}")
                // DO NOT create placeholder - return null so caller knows capture failed
                null
            }
        } catch (e: Exception) {
            log.error("Failed to capture preview for ${previewFunction.name}: ${e.message}", e)
            null
        }
    }


    /**
     * Strategy 1: Try to capture using Android Studio's preview rendering APIs
     *
     * This attempts to use the IntelliJ Android plugin's preview infrastructure.
     * This is the ONLY method we use - no screenshot fallbacks.
     */
    private fun tryCaptureViaPreviewAPI(previewFunction: PreviewFunction): BufferedImage? {
        return try {
            // Try to load the Android plugin preview classes
            // If they're not available, this will throw ClassNotFoundException
            val captured = tryAndroidPluginCapture(previewFunction)
            if (captured != null) {
                log.info("✓ Captured via Android plugin Preview API for: ${previewFunction.name}")
            } else {
                log.info("Android plugin capture returned null for: ${previewFunction.name}")
            }
            captured
        } catch (e: ClassNotFoundException) {
            log.warn("Android plugin classes not available: ${e.message}")
            null
        } catch (e: NoClassDefFoundError) {
            log.warn("Android plugin not loaded: ${e.message}")
            null
        } catch (e: Exception) {
            log.warn("Failed to capture via Preview API for ${previewFunction.name}: ${e.message}", e)
            null
        }
    }

    /**
     * Attempt to capture using the Android plugin's Compose preview infrastructure.
     *
     * This is separated into its own function so that ClassNotFoundException
     * can be caught if the Android plugin classes aren't available.
     *
     * The Android plugin provides classes like:
     * - com.android.tools.idea.compose.preview.ComposePreviewManager
     * - com.android.tools.idea.compose.preview.ComposePreviewRepresentation
     * - com.android.tools.idea.uibuilder.surface.NlDesignSurface
     * - com.android.tools.rendering.RenderResult
     *
     * We use reflection to access these classes, so ClassNotFoundException
     * can occur if the Android plugin classes aren't loaded yet.
     */
    private fun tryAndroidPluginCapture(previewFunction: PreviewFunction): BufferedImage? {
        return try {
            val androidCapture = AndroidPluginPreviewCapture(project)
            androidCapture.captureFromAndroidPlugin(previewFunction)
        } catch (e: Exception) {
            log.debug("Android plugin capture failed: ${e.message}")
            null
        }
    }

    /**
     * Capture all visible previews using the Android plugin.
     * This is useful when the preview panel is already open.
     */
    fun captureAllVisiblePreviews(): List<PreviewImageData> {
        return try {
            val androidCapture = AndroidPluginPreviewCapture(project)
            androidCapture.captureAllVisiblePreviews()
        } catch (e: Exception) {
            log.debug("Failed to capture visible previews: ${e.message}")
            emptyList()
        }
    }

    /**
     * Capture a Swing component as an image
     * (Useful when you have access to the rendered preview component)
     */
    fun captureComponent(component: JComponent): BufferedImage {
        val size = component.size
        val image = BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_ARGB)
        val g2d = image.createGraphics()
        component.paint(g2d)
        g2d.dispose()
        return image
    }

    /**
     * Batch capture all previews in a file
     * 
     * Strategy:
     * 1. First try to capture all visible previews from the Android plugin (if preview panel is open)
     * 2. If that fails, capture each preview individually (may create placeholders)
     */
    fun captureAllPreviews(psiFile: PsiFile?): List<PreviewImageData> {
        // findPreviewsInFile already wraps PSI access in runReadAction
        val previews = findPreviewsInFile(psiFile)
        log.info("Found ${previews.size} previews in ${psiFile?.name}")

        // Strategy 1: Try to capture all visible previews at once from the Android plugin
        // This avoids capturing the same preview panel multiple times
        // Pass the psiFile so it can match scene managers to actual preview functions
        try {
            val androidCapture = AndroidPluginPreviewCapture(project)
            val visiblePreviews = androidCapture.captureAllVisiblePreviews(psiFile)
            if (visiblePreviews.isNotEmpty() && visiblePreviews.size == previews.size) {
                log.info("Captured ${visiblePreviews.size} previews from visible preview panel (matches ${previews.size} previews in file)")
                return visiblePreviews
            } else if (visiblePreviews.isNotEmpty()) {
                log.info("Captured ${visiblePreviews.size} previews from visible preview panel, but expected ${previews.size}. Falling back to individual capture.")
            }
        } catch (e: Exception) {
            log.debug("Failed to capture visible previews, falling back to individual capture: ${e.message}")
        }

        // Strategy 2: Capture each preview individually
        // This will create placeholders if preview panel is not open
        val capturedPreviews = mutableMapOf<String, PreviewImageData>()
        
        previews.forEach { preview ->
            // Skip if we already captured this preview
            if (capturedPreviews.containsKey(preview.name)) {
                log.debug("Skipping duplicate preview: ${preview.name}")
                return@forEach
            }
            
            capturePreviewImage(preview)?.let { image ->
                capturedPreviews[preview.name] = PreviewImageData(
                    functionName = preview.name,
                    image = image,
                    parameters = preview.parameters
                )
            }
        }

        return capturedPreviews.values.toList()
    }
}

/**
 * Extension function to convert BufferedImage to base64 for AI processing
 */
fun BufferedImage.toBase64(): String {
    val outputStream = java.io.ByteArrayOutputStream()
    javax.imageio.ImageIO.write(this, "PNG", outputStream)
    return java.util.Base64.getEncoder().encodeToString(outputStream.toByteArray())
}
