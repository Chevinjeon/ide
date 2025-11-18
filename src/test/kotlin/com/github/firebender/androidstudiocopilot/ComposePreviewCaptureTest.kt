package com.github.firebender.androidstudiocopilot

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.junit.Test

/**
 * Comprehensive tests for Compose Preview Capture functionality
 */
class ComposePreviewCaptureTest : BasePlatformTestCase() {

    @Test
    fun `test finding preview functions in file`() {
        val fileContent = """
            package com.example
            
            import androidx.compose.ui.tooling.preview.Preview
            import androidx.compose.runtime.Composable
            
            @Preview
            @Composable
            fun MyPreview() {
                Text("Hello")
            }
            
            @Preview(name = "Dark", widthDp = 400, heightDp = 800)
            @Composable
            fun DarkPreview() {
                Text("Dark Mode")
            }
            
            @Composable
            fun NotAPreview() {
                Text("Not a preview")
            }
        """.trimIndent()
        
        val psiFile = myFixture.configureByText("Test.kt", fileContent)
        val capture = ComposePreviewCapture(project)
        val previews = capture.findPreviewsInFile(psiFile)
        
        assertEquals("Should find 2 preview functions", 2, previews.size)
        assertEquals("MyPreview", previews[0].name)
        assertEquals("DarkPreview", previews[1].name)
    }

    @Test
    fun `test extracting preview parameters`() {
        val fileContent = """
            package com.example
            
            import androidx.compose.ui.tooling.preview.Preview
            import androidx.compose.runtime.Composable
            
            @Preview(
                name = "Phone",
                widthDp = 400,
                heightDp = 800,
                showSystemUi = true,
                showBackground = true,
                fontScale = 1.5f,
                device = "spec:width=400dp,height=800dp"
            )
            @Composable
            fun ParameterizedPreview() {
                Text("Test")
            }
        """.trimIndent()
        
        val psiFile = myFixture.configureByText("Test.kt", fileContent)
        val capture = ComposePreviewCapture(project)
        val previews = capture.findPreviewsInFile(psiFile)
        
        assertEquals(1, previews.size)
        val params = previews[0].parameters
        assertEquals("Phone", params.name)
        assertEquals(400, params.widthDp)
        assertEquals(800, params.heightDp)
        assertTrue(params.showSystemUi)
        assertTrue(params.showBackground)
        assertEquals(1.5f, params.fontScale)
        assertTrue(params.device.contains("400dp"))
    }

    @Test
    fun `test capturing preview image returns non-null`() {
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
        val previews = capture.findPreviewsInFile(psiFile)
        
        assertFalse("Should find at least one preview", previews.isEmpty())
        
        val image = capture.capturePreviewImage(previews[0])
        assertNotNull("Should return an image (even if placeholder)", image)
        assertTrue("Image should have positive dimensions", image!!.width > 0 && image.height > 0)
    }

    @Test
    fun `test capturing all previews in file`() {
        val fileContent = """
            package com.example
            
            import androidx.compose.ui.tooling.preview.Preview
            import androidx.compose.runtime.Composable
            
            @Preview
            @Composable
            fun Preview1() {
                Text("One")
            }
            
            @Preview
            @Composable
            fun Preview2() {
                Text("Two")
            }
            
            @Preview
            @Composable
            fun Preview3() {
                Text("Three")
            }
        """.trimIndent()
        
        val psiFile = myFixture.configureByText("Test.kt", fileContent)
        val capture = ComposePreviewCapture(project)
        val previewData = capture.captureAllPreviews(psiFile)
        
        assertEquals("Should capture all 3 previews", 3, previewData.size)
        previewData.forEach { data ->
            assertNotNull("Each preview should have an image", data.image)
            assertTrue("Each preview should have a function name", data.functionName.isNotEmpty())
        }
    }

    @Test
    fun `test base64 encoding of images`() {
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
        val previews = capture.findPreviewsInFile(psiFile)
        val image = capture.capturePreviewImage(previews[0])
        
        assertNotNull(image)
        val base64 = image!!.toBase64()
        assertTrue("Base64 string should not be empty", base64.isNotEmpty())
        assertTrue("Base64 should start with valid prefix", 
            base64.length > 100) // PNG base64 should be substantial
    }

    @Test
    fun `test enhanced placeholder includes metadata`() {
        val fileContent = """
            package com.example
            
            import androidx.compose.ui.tooling.preview.Preview
            import androidx.compose.runtime.Composable
            
            @Preview(name = "Test", widthDp = 400, heightDp = 800)
            @Composable
            fun MyPreview() {
                Text("Hello")
            }
        """.trimIndent()
        
        val psiFile = myFixture.configureByText("Test.kt", fileContent)
        val capture = ComposePreviewCapture(project)
        val previews = capture.findPreviewsInFile(psiFile)
        val image = capture.capturePreviewImage(previews[0])
        
        assertNotNull(image)
        // Enhanced placeholder should have correct dimensions
        assertEquals(400, image!!.width)
        assertEquals(800, image.height)
    }

    @Test
    fun `test file without previews returns empty list`() {
        val fileContent = """
            package com.example
            
            import androidx.compose.runtime.Composable
            
            @Composable
            fun NotAPreview() {
                Text("Not a preview")
            }
        """.trimIndent()
        
        val psiFile = myFixture.configureByText("Test.kt", fileContent)
        val capture = ComposePreviewCapture(project)
        val previews = capture.findPreviewsInFile(psiFile)
        
        assertTrue("Should return empty list for file without previews", previews.isEmpty())
    }

    @Test
    fun `test component capture utility`() {
        val capture = ComposePreviewCapture(project)
        
        // Create a test component
        val component = javax.swing.JPanel()
        component.size = java.awt.Dimension(200, 100)
        component.background = java.awt.Color.WHITE
        
        val image = capture.captureComponent(component)
        
        assertNotNull("Should capture component as image", image)
        assertEquals("Image width should match component", 200, image.width)
        assertEquals("Image height should match component", 100, image.height)
    }
}

