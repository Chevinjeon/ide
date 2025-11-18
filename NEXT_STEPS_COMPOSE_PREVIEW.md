# Next Steps: Compose Preview Image Extraction

## What Has Been Implemented

I've created a foundational system for capturing Jetpack Compose preview images in your Firebender
plugin:

### 1. Core Service (`ComposePreviewService.kt`)

- Project-level service for managing preview capture
- Async operations with coroutines
- Image saving functionality
- Lifecycle management

### 2. Preview Capture Logic (`ComposePreviewCapture.kt`)

- PSI traversal to find `@Preview` annotated functions
- Preview parameter extraction (widthDp, heightDp, device, etc.)
- Placeholder image generation
- Base64 encoding for AI transmission

### 3. User Action (`CapturePreviewAction.kt`)

- Context menu action "Capture Compose Preview for AI"
- Async execution with user feedback
- Error handling and progress indication

### 4. Plugin Registration

- Action registered in `android-design.xml`
- Available in editor right-click menu

## What Needs to Be Done

### Priority 1: Actual Preview Rendering

The current implementation creates **placeholder images**. You need to implement actual preview
capture using one of these approaches:

#### Option A: Use Android Studio's Preview System (Recommended)

Research and use Android Studio's internal preview APIs:

```kotlin
// Example of what you need to find:
import com.android.tools.idea.compose.preview.ComposePreviewManager
import com.android.tools.idea.compose.preview.PreviewElementProvider

fun capturePreviewImage(previewFunction: PreviewFunction): BufferedImage? {
    val previewManager = ComposePreviewManager.getInstance(project)
    
    // 1. Get or create preview representation
    val previewElement = createPreviewElement(previewFunction)
    
    // 2. Request rendering (this may be async)
    val renderFuture = previewManager.renderPreview(previewElement)
    
    // 3. Wait for render completion
    val previewPanel = renderFuture.get(30, TimeUnit.SECONDS)
    
    // 4. Capture the panel as image
    return captureComponent(previewPanel)
}
```

**Resources to investigate:**

- `com.android.tools.idea.compose.preview` package
- `ComposePreviewRepresentation` class
- `ComposePreviewManager` class
- Android Studio source code on GitHub

#### Option B: Screenshot-Based Approach

Capture from visible preview panel:

```kotlin
fun captureVisiblePreview(editor: Editor, offset: Int): BufferedImage? {
    // 1. Find the preview panel showing this function
    val previewPanel = findPreviewPanelForOffset(editor, offset)
    
    // 2. Ensure it's visible and rendered
    waitForRender(previewPanel)
    
    // 3. Use PixelCopy or component painting
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        captureWithPixelCopy(previewPanel)
    } else {
        captureWithPaint(previewPanel)
    }
}
```

### Priority 2: Integration with Firebender AI Agent

Connect the captured images to your existing AI chat system:

```kotlin
// In CapturePreviewAction, after capturing:
service.captureAndProcessPreviews(psiFile) { previewData ->
    // Send to your existing AI agent
    val message = buildAIMessage(previewData)
    chatService.sendMessage(message)
}

private fun buildAIMessage(previews: List<PreviewImageData>): ChatMessage {
    return ChatMessage(
        role = "user",
        content = "Analyze these Compose UI previews...",
        images = previews.map { it.image.toBase64() }
    )
}
```

### Priority 3: Enhanced Features

#### Automatic Preview Monitoring

Monitor file changes and auto-capture previews:

```kotlin
@Service
class PreviewMonitorService(project: Project) {
    init {
        project.messageBus.connect().subscribe(
            VirtualFileManager.VFS_CHANGES,
            object : BulkFileListener {
                override fun after(events: List<VFileEvent>) {
                    events.forEach { event ->
                        val file = event.file
                        if (file?.extension == "kt") {
                            checkForPreviewChanges(file)
                        }
                    }
                }
            }
        )
    }
}
```

#### Preview Diff Analysis

Compare preview changes between commits:

```kotlin
fun analyzePreviewChanges(oldCommit: String, newCommit: String) {
    val oldPreviews = capturePreviewsAtCommit(oldCommit)
    val newPreviews = capturePreviewsAtCommit(newCommit)
    
    val diff = comparePreviewSets(oldPreviews, newPreviews)
    sendDiffToAI(diff)
}
```

#### Batch Processing

Process all previews in a project:

```kotlin
fun captureAllProjectPreviews(project: Project): List<PreviewImageData> {
    val scope = GlobalSearchScope.projectScope(project)
    val ktFiles = FilenameIndex.getFilesByName(
        project, "*.kt", scope
    )
    
    return ktFiles.flatMap { psiFile ->
        capture.captureAllPreviews(psiFile)
    }
}
```

### Priority 4: Testing Infrastructure

Add tests for preview capture:

```kotlin
class ComposePreviewCaptureTest {
    @Test
    fun `finds preview functions in file`() {
        val psiFile = myFixture.configureByText(
            "Test.kt",
            """
            @Preview
            @Composable
            fun MyPreview() {
                Text("Hello")
            }
            """.trimIndent()
        )
        
        val capture = ComposePreviewCapture(project)
        val previews = capture.findPreviewsInFile(psiFile)
        
        assertEquals(1, previews.size)
        assertEquals("MyPreview", previews[0].name)
    }
    
    @Test
    fun `extracts preview parameters correctly`() {
        // Test parameter extraction logic
    }
}
```

## Research Tasks

### 1. Android Studio API Investigation

**Files to examine in Android Studio source:**

- `tools/adt/idea/compose-designer/src/com/android/tools/idea/compose/preview/`
- `ComposePreviewManager.kt`
- `ComposePreviewRepresentation.kt`
- `PreviewElementProvider.kt`

**How to access:**

```bash
# Clone Android Studio source
git clone https://android.googlesource.com/platform/tools/adt/idea
cd idea/compose-designer
# Search for preview rendering code
grep -r "renderPreview" src/
```

### 2. Existing Solutions Analysis

Study these projects for implementation patterns:

1. **HotPreview for Compose Multiplatform**
    - GitHub: `timo-drick/Multiplatform-Preview`
    - Shows how to render previews in IntelliJ plugin
    - Study the `PreviewRenderService`

2. **Compose Screenshot Library**
    - GitHub: `SmartToolFactory/Compose-Screenshot`
    - Shows component capture techniques
    - Study the `ScreenshotBox` implementation

3. **Screenshot Testing Playground**
    - GitHub: `sergio-sastre/Android-screenshot-testing-playground`
    - Multiple approaches for different scenarios
    - Study Paparazzi integration

### 3. Plugin Development References

**IntelliJ Platform Plugin SDK:**

- [PSI Cookbook](https://plugins.jetbrains.com/docs/intellij/psi-cookbook.html)
- [Working with Custom Languages](https://plugins.jetbrains.com/docs/intellij/custom-language-support.html)
- [Virtual File System](https://plugins.jetbrains.com/docs/intellij/virtual-file-system.html)

**Android Studio Plugin Development:**

- [Android Plugin Development Guide](https://developer.android.com/studio/build/extending-agp)
- [Accessing Android APIs](https://plugins.jetbrains.com/docs/intellij/android-studio.html)

## Testing Your Implementation

### Manual Testing

1. Create a test Kotlin file with previews:

```kotlin
// TestPreviews.kt
@Preview(widthDp = 400, heightDp = 800)
@Composable
fun PhonePreview() {
    MaterialTheme {
        Text("Hello World")
    }
}

@Preview(name = "Tablet", widthDp = 1000, heightDp = 800)
@Composable
fun TabletPreview() {
    MaterialTheme {
        Text("Hello Tablet")
    }
}
```

2. Right-click in the editor
3. Select "Capture Compose Preview for AI"
4. Check:
    - Does it find both previews?
    - Are parameters extracted correctly?
    - Are images saved to temp directory?

### Automated Testing

```kotlin
class ComposePreviewIntegrationTest : BasePlatformTestCase() {
    
    fun `test preview capture flow`() {
        // Setup test file
        val psiFile = myFixture.configureByText(/* ... */)
        
        // Execute action
        val action = CapturePreviewAction()
        action.actionPerformed(testActionEvent)
        
        // Verify results
        // Check temp directory for images
        // Verify AI agent received images
    }
}
```

## Integration Points

### With Existing Firebender Features

1. **Chat Integration**
   ```kotlin
   // In your chat service
   fun analyzePreviewImages(images: List<BufferedImage>) {
       val prompt = """
           Analyze these Compose UI previews:
           - Check for accessibility issues
           - Suggest UI/UX improvements
           - Verify design system compliance
       """.trimIndent()
       
       sendMessageWithImages(prompt, images)
   }
   ```

2. **Agent Tools**
   ```kotlin
   // Add as an agent tool
   @Tool(name = "capture_compose_preview")
   fun capturePreview(fileName: String): String {
       val psiFile = findFile(fileName)
       val previews = capture.captureAllPreviews(psiFile)
       return "Captured ${previews.size} previews"
   }
   ```

3. **Background Agents**
   ```kotlin
   // Let agents capture previews independently
   backgroundAgent.addCapability("preview_capture") {
       captureAndAnalyzePreviews(targetFile)
   }
   ```

## Success Metrics

- ✅ Can find all `@Preview` functions in a file
- ✅ Can extract preview parameters correctly
- 🔄 Can render actual preview (not just placeholder)
- 🔄 Can capture high-quality images
- 🔄 Can send images to AI agent
- 🔄 AI provides meaningful feedback on previews

## Questions to Answer

1. **Does Android Studio expose preview rendering APIs publicly?**
    - If not, what alternatives exist?

2. **How to handle preview rendering wait times?**
    - Async with callbacks?
    - Polling until render complete?

3. **What image format is best for AI processing?**
    - PNG for quality?
    - JPEG for size?
    - WebP for balance?

4. **How to handle multiple preview configurations?**
    - Batch all at once?
    - User selects specific previews?

5. **How to integrate with existing screenshot testing?**
    - Reuse test infrastructure?
    - Separate system?

## Need Help?

If you encounter issues:

1. Check IntelliJ/Android Studio logs: `Help > Show Log in Finder`
2. Enable debug logging for your plugin
3. Test with simple preview first, then complex ones
4. Check if preview renders manually in IDE before capture
5. Verify project is built (previews need compiled code)

## Conclusion

You now have a solid foundation for Compose preview capture. The main work remaining is:

1. **Implement actual preview rendering** (most important)
2. **Integrate with Firebender AI agent**
3. **Add robust error handling**
4. **Create comprehensive tests**

Good luck! This feature will be a powerful addition to Firebender. 🔥
