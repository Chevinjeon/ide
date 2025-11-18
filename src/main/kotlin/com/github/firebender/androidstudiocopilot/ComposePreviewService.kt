package com.github.firebender.androidstudiocopilot

import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import kotlinx.coroutines.CoroutineScope
import org.jetbrains.kotlin.psi.KtNamedFunction
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * Service for capturing and processing Compose Preview images.
 *
 * This service provides functionality to:
 * - Find @Preview annotated composable functions
 * - Render preview images from those functions
 * - Manage preview lifecycle
 */
@Service(Service.Level.PROJECT)
class ComposePreviewService(
    private val project: Project,
    private val cs: CoroutineScope
) {
    private val log = logger<ComposePreviewService>()

    init {
        log.info("ComposePreviewService initialized for project: ${project.name}")
    }

    /**
     * Find all @Preview annotated functions in a file
     */
    fun findPreviewFunctions(psiFile: PsiFile): List<PreviewFunction> {
        val capture = ComposePreviewCapture(project)
        return capture.findPreviewsInFile(psiFile)
    }

    /**
     * Extract a screenshot of a specific preview function
     */
    fun capturePreview(previewFunction: PreviewFunction): BufferedImage? {
        val capture = ComposePreviewCapture(project)
        return capture.capturePreviewImage(previewFunction)
    }

    /**
     * Save a preview image to disk
     */
    fun savePreviewImage(image: BufferedImage, outputPath: String): Boolean {
        return try {
            val file = File(outputPath)
            file.parentFile?.mkdirs()
            ImageIO.write(image, "PNG", file)
            log.info("Saved preview image to: $outputPath")
            true
        } catch (e: Exception) {
            log.error("Failed to save preview image", e)
            false
        }
    }

    /**
     * Send preview images to AI agent for processing
     */
    fun sendPreviewsToAI(previewData: List<PreviewImageData>) {
        // Convert images to base64 and send to AI agent
        previewData.forEach { data ->
            try {
                // Use the extension function from ComposePreviewCapture
                val base64Image = data.image.toBase64()
                // TODO: Replace with actual Firebender chat service integration
                log.info("Sending preview ${data.functionName} to AI agent (${base64Image.length} chars)")
                // sendToFirebenderChat(base64Image, data.functionName, data.parameters)
            } catch (e: Exception) {
                log.error("Failed to send preview to AI: ${e.message}", e)
            }
        }
    }

    /**
     * Dispose resources
     */
    fun dispose() {
        // Cleanup any resources
        log.info("ComposePreviewService disposed")
    }
}

/**
 * Represents a Compose Preview function
 */
data class PreviewFunction(
    val name: String,
    val psiElement: PsiElement,
    val parameters: PreviewParameters
)

/**
 * Preview annotation parameters
 */
data class PreviewParameters(
    val name: String? = null,
    val group: String? = null,
    val widthDp: Int = -1,
    val heightDp: Int = -1,
    val locale: String = "",
    val fontScale: Float = 1f,
    val showSystemUi: Boolean = false,
    val showBackground: Boolean = false,
    val backgroundColor: Long = 0,
    val uiMode: Int = 0,
    val device: String = "",
    val apiLevel: Int = -1
)

/**
 * Captured preview image with metadata
 */
data class PreviewImageData(
    val functionName: String,
    val image: BufferedImage,
    val parameters: PreviewParameters
)
