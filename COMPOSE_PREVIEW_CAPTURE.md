# Compose Preview Image Capture for AI Processing

## Overview

This implementation provides functionality to extract images from Jetpack Compose `@Preview`
functions and send them to an AI agent for processing. This is useful for:

- UI testing and validation
- Automated screenshot testing
- AI-assisted UI feedback and improvements
- Design consistency checking
- Accessibility analysis

## Architecture

### Core Components

1. **ComposePreviewService** (`ComposePreviewService.kt`)
    - Project-level service managing preview capture lifecycle
    - Coordinates preview finding, rendering, and image extraction
    - Handles async operations with coroutines

2. **ComposePreviewCapture** (`ComposePreviewCapture.kt`)
    - PSI traversal to find `@Preview` annotated functions
    - Parameter extraction from preview annotations
    - Image capture from rendered previews
    - Base64 encoding for AI transmission

3. **CapturePreviewAction** (`actions/CapturePreviewAction.kt`)
    - IntelliJ action to trigger preview capture
    - User-facing interface for the feature
    - Async execution with progress feedback

## How It Works

### 1. Finding Preview Functions

The system uses IntelliJ's PSI (Program Structure Interface) to find Compose preview functions:

```kotlin
fun findPreviewsInFile(psiFile: PsiFile): List<PreviewFunction> {
    // Traverse PSI tree to find @Preview + @Composable functions
    // Extract annotation parameters
    // Return structured preview data
}
```

### 2. Extracting Preview Parameters

Preview annotations can contain configuration:

```kotlin
@Preview(
    name = "Phone Dark",
    widthDp = 400,
    heightDp = 800,
    showSystemUi = true,
    uiMode = UI_MODE_NIGHT_YES
)
@Composable
fun MyPreview() { ... }
```

These parameters are extracted and used to configure the preview rendering.

### 3. Capturing the Image

Two approaches are possible:

#### Approach A: Using Android Studio's Preview System (Recommended)

This would leverage the existing preview rendering infrastructure:

```kotlin
// Access ComposePreviewManager (Android Studio API)
val previewManager = ComposePreviewManager.getInstance(project)
val previewView = previewManager.renderPreview(previewFunction)
val image = captureComponent(previewView)
```

**Pros:**

- Uses official rendering system
- Accurate preview representation
- Handles complex previews correctly

**Cons:**

- Requires Android Studio APIs (not available in base IntelliJ)
- More complex integration

#### Approach B: Screenshot-Based Capture

Capture the preview from the Android Studio preview panel:

```kotlin
val view = LocalView.current
var composableBounds by remember { mutableStateOf<Rect?>(null) }

// Get bounds using Modifier.onGloballyPositioned
// Use PixelCopy to capture the view
```

**Pros:**

- Works with any visible preview
- Simpler implementation

**Cons:**

- Requires preview to be visible
- May capture UI chrome

### 4. Sending to AI Agent

Once captured, images can be:

1. Saved temporarily to disk
2. Converted to base64 for API transmission
3. Sent to AI agent with context about the preview

```kotlin
fun sendToAI(previewData: PreviewImageData) {
    val base64Image = previewData.image.toBase64()
    
    // Send to your AI agent with prompt like:
    // "Analyze this Jetpack Compose UI preview for:
    //  - Design issues
    //  - Accessibility concerns
    //  - Best practice violations"
}
```

## Usage

### For Users

1. Open a Kotlin file with `@Preview` composable functions
2. Right-click in the editor
3. Select "Capture Compose Preview for AI" from the context menu
4. The system will:
    - Find all preview functions
    - Capture their rendered output
    - Save images to a temporary directory
    - Optionally send to AI for analysis

### For Developers

```kotlin
// Get the service
val service = project.service<ComposePreviewService>()

// Find previews in a file
val capture = ComposePreviewCapture(project)
val previews = capture.findPreviewsInFile(psiFile)

// Capture specific preview
val image = capture.capturePreviewImage(previews[0])

// Save image
service.savePreviewImage(image, "/path/to/output.png")

// Or capture all at once
val allPreviews = capture.captureAllPreviews(psiFile)
```

## Integration with IntelliJ/Android Studio

### Dependencies

Add to `build.gradle.kts`:

```kotlin
dependencies {
    // For Android Studio only
    intellijPlatform {
        bundledPlugins(listOf(
            "org.jetbrains.android",
            "com.android.tools.design"
        ))
    }
}
```

### Action Registration

Add to `plugin.xml`:

```xml
<actions>
    <action 
        id="ComposePreviewCapture.Capture"
        class="com.github.firebender.androidstudiocopilot.actions.CapturePreviewAction"
        text="Capture Compose Preview for AI"
        description="Capture Jetpack Compose preview images for AI processing">
        <add-to-group group-id="EditorPopupMenu" anchor="last"/>
    </action>
</actions>
```

## Future Enhancements

### Screenshot Testing Integration

Integrate with existing screenshot testing libraries:

- **Paparazzi**: JVM-based screenshot testing
- **Roborazzi**: Robolectric-based testing
- **Android's Compose Screenshot Testing**: Official tool

```kotlin
// Example integration with Paparazzi
class PreviewScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi()
    
    @Test
    fun captureAllPreviews() {
        val previews = findPreviewsInFile(myFile)
        previews.forEach { preview ->
            paparazzi.snapshot {
                preview.render()
            }
        }
    }
}
```

### AI Analysis Features

- **UI/UX Feedback**: "This layout may have accessibility issues"
- **Design System Compliance**: "Component doesn't match design system"
- **Performance Suggestions**: "Consider using LazyColumn for scrolling"
- **Best Practices**: "Add content descriptions for accessibility"

### Batch Processing

Process all previews in a module or project:

```kotlin
fun captureAllPreviewsInProject(project: Project): List<PreviewImageData> {
    val kotlinFiles = findAllKotlinFiles(project)
    return kotlinFiles.flatMap { file ->
        capture.captureAllPreviews(file)
    }
}
```

## References

### Official Documentation

- [Compose Preview Screenshot Testing](https://developer.android.com/studio/preview/compose-screenshot-testing)
- [IntelliJ PSI Documentation](https://plugins.jetbrains.com/docs/intellij/psi.html)
- [Android Compose Preview API](https://developer.android.com/reference/kotlin/androidx/compose/ui/tooling/preview/Preview)

### Libraries & Tools

- [Screenshot Testing Playground](https://github.com/sergio-sastre/Android-screenshot-testing-playground)
- [Paparazzi](https://github.com/cashapp/paparazzi)
- [Compose Multiplatform HotPreview](https://github.com/timo-drick/Multiplatform-Preview)
- [SmartToolFactory Compose-Screenshot](https://github.com/SmartToolFactory/Compose-Screenshot)

### Community Resources

- [Taking Screenshots in Compose](https://stackoverflow.com/questions/63861095/jetpack-compose-take-screenshot-of-composable-function)
- [Bitmap from Composable](https://github.com/JohannBlake/bitmap-from-composable)
- [Compose Preview Automation](https://proandroiddev.com/automate-screenshot-testing-for-compose-previews-via-reflection-e6eb0f8fd977)

## Limitations

### Current Implementation

1. **Placeholder Images**: Currently generates placeholder images instead of actual previews
2. **Android Studio Only**: Requires Android Studio-specific APIs for full functionality
3. **Visible Previews**: Some approaches require previews to be visible in IDE
4. **Performance**: Rendering multiple previews can be resource-intensive

### Technical Challenges

1. **Preview Rendering**: Android Studio's preview system is not fully exposed as public API
2. **Async Rendering**: Previews may take time to render, requiring wait mechanisms
3. **Resource Loading**: Preview resources (images, strings) must be available
4. **Build State**: Project must be compiled for previews to work

## Contributing

To implement actual preview capture:

1. Investigate Android Studio's `ComposePreviewManager` and related classes
2. Use IntelliJ's internal APIs for accessing preview panels
3. Implement proper wait mechanisms for async rendering
4. Add error handling for various preview configurations
5. Test with different Compose versions and project setups

## License

This implementation is part of the Firebender project and follows its licensing terms.
