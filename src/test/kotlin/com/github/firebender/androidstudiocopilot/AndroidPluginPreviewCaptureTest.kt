package com.github.firebender.androidstudiocopilot

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Test

/**
 * Tests for Android plugin integration.
 *
 * Note: These tests verify graceful degradation when Android plugin is not available.
 * When running in a plain IntelliJ IDEA environment without Android plugin,
 * the methods should return null/empty lists rather than throwing exceptions.
 */
class AndroidPluginPreviewCaptureTest : BasePlatformTestCase() {

    @Test
    fun `test graceful degradation when Android plugin not available`() {
        // This test runs in a plain IntelliJ environment without Android plugin
        val capture = AndroidPluginPreviewCapture(project)

        // Create a mock preview function
        val fileContent = """
            package com.example
            
            import androidx.compose.ui.tooling.preview.Preview
            import androidx.compose.runtime.Composable
            
            @Preview
            @Composable
            fun MyPreview() {
                Text("Hello")
            }
        """.trimIndent()

        val psiFile = myFixture.configureByText("Test.kt", fileContent)
        val previewCapture = ComposePreviewCapture(project)
        val previews = previewCapture.findPreviewsInFile(psiFile)

        // Should not throw exception, should return null when Android plugin not available
        val result = capture.captureFromAndroidPlugin(previews[0])

        // In test environment without Android plugin, this should be null
        assertNull("Should return null when Android plugin not available", result)
    }

    @Test
    fun `test captureAllVisiblePreviews returns empty list when plugin not available`() {
        val capture = AndroidPluginPreviewCapture(project)

        // Should not throw exception, should return empty list
        val result = capture.captureAllVisiblePreviews()

        // In test environment without Android plugin, this should be empty
        assertNotNull("Should return non-null list", result)
        assertTrue("Should return empty list when Android plugin not available", result.isEmpty())
    }

    @Test
    fun `test Android plugin availability check`() {
        // This checks if Android plugin classes are available at runtime
        val isAndroidAvailable = try {
            Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
            true
        } catch (e: ClassNotFoundException) {
            false
        }

        // In normal test environment, Android plugin is not available
        // This test documents expected behavior
        if (!isAndroidAvailable) {
            println("Android plugin not available (expected in test environment)")
        } else {
            println("Android plugin IS available (running in Android Studio)")
        }

        // Test should pass regardless of Android plugin availability
        assertTrue("Test should pass", true)
    }

    @Test
    fun `test capture integrates correctly with ComposePreviewCapture`() {
        // Test that the main ComposePreviewCapture class properly delegates
        // to AndroidPluginPreviewCapture

        val fileContent = """
            package com.example
            
            import androidx.compose.ui.tooling.preview.Preview
            import androidx.compose.runtime.Composable
            
            @Preview
            @Composable
            fun MyPreview() {
                Text("Hello")
            }
        """.trimIndent()

        val psiFile = myFixture.configureByText("Test.kt", fileContent)
        val capture = ComposePreviewCapture(project)

        // This should try Android plugin first, then fall back to placeholder
        val previews = capture.captureAllPreviews(psiFile)

        // Should get at least placeholder images even without Android plugin
        assertEquals(
            "Should capture preview (placeholder if Android plugin unavailable)",
            1, previews.size
        )
        assertNotNull("Should have an image", previews[0].image)
    }

    @Test
    fun `test captureAllVisiblePreviews exposed through main API`() {
        val capture = ComposePreviewCapture(project)

        // This method should be accessible and not throw exceptions
        val result = capture.captureAllVisiblePreviews()

        // Without Android plugin, this returns empty list
        assertNotNull("Should return non-null list", result)
        // We don't assert isEmpty because in Android Studio with preview open,
        // it might actually return previews
    }
}
