# Android Plugin Integration Guide

This document explains how the Compose Preview Capture plugin integrates with IntelliJ's Android
plugin infrastructure to capture real rendered previews.

## Overview

The IntelliJ Android plugin (`org.jetbrains.android` and `com.android.tools.design`) provides
comprehensive APIs for working with Compose previews. Our plugin leverages these APIs to capture
rendered preview images.

## Plugin Dependencies

In `plugin.xml`, we declare optional dependencies on the Android plugins:

```xml
<depends optional="true" config-file="android.xml">org.jetbrains.android</depends>
<depends optional="true" config-file="android-design.xml">com.android.tools.design</depends>
```

This allows our plugin to:

- Work in plain IntelliJ IDEA (without Android support) by falling back to placeholders
- Use full Android preview APIs when running in Android Studio

## Key Android Plugin Classes

### 1. Preview Management

#### `ComposePreviewManager`

- **Package**: `com.android.tools.idea.compose.preview`
- **Purpose**: Manages the lifecycle of Compose previews in the IDE
- **Key Methods**:
    - `getInstance(project: Project)` - Get the manager for a project
    - `getRepresentation()` - Get the current preview representation

#### `ComposePreviewRepresentation`

- **Package**: `com.android.tools.idea.compose.preview`
- **Purpose**: Represents the UI component that displays previews
- **Key Methods**:
    - `getSurface()` - Get the design surface where previews are rendered

### 2. Rendering Infrastructure

#### `NlDesignSurface`

- **Package**: `com.android.tools.idea.uibuilder.surface`
- **Purpose**: The design surface that hosts multiple preview scenes
- **Key Methods**:
    - `getSceneManagers()` - Get all active scene managers (one per preview)

#### `LayoutlibSceneManager`

- **Package**: `com.android.tools.idea.uibuilder.scene`
- **Purpose**: Manages a single preview scene and its rendering
- **Key Methods**:
    - `getRenderResult()` - Get the result of the last render
    - `getModel()` - Get the model (contains preview metadata)
    - `requestRender()` - Request a new render

#### `RenderResult`

- **Package**: `com.android.tools.rendering`
- **Purpose**: Contains the rendered image and rendering metadata
- **Key Methods**:
    - `getRenderedImage()` - Get the rendered image
    - `isSuccess()` - Check if rendering succeeded

### 3. Preview Elements

#### `PreviewElement<T>`

- **Package**: `com.android.tools.preview`
- **Purpose**: Interface representing a single preview
- **Properties**:
    - `displaySettings` - How the preview should be displayed
    - `configuration` - Device configuration (size, density, etc.)

#### `ComposePreviewElementInstance<T>`

- **Package**: `com.android.tools.preview`
- **Purpose**: A specific instance of a Compose preview
- **Properties**:
    - `methodFqn` - Fully qualified name of the preview function
    - `displaySettings` - Display settings (name, decoration, etc.)
    - `configuration` - Preview configuration

#### `PreviewConfiguration`

- **Package**: `com.android.tools.preview`
- **Purpose**: Configuration for preview rendering
- **Properties**:
    - `widthDp`, `heightDp` - Dimensions
    - `fontScale` - Font scaling
    - `uiMode` - UI mode (light/dark theme, etc.)
    - `device` - Device specification

## Implementation Strategy

### Approach 1: Capture from Active Preview (Recommended)

When the user has a preview panel open, we can directly capture from the rendered scenes:

```kotlin
fun captureFromActivePreview(project: Project): List<BufferedImage> {
    // 1. Get the preview manager
    val previewManager = ComposePreviewManager.getInstance(project)
    
    // 2. Get the preview representation (UI component)
    val representation = previewManager.representation as? ComposePreviewRepresentation
    
    // 3. Get the design surface
    val surface = representation?.surface as? NlDesignSurface
    
    // 4. Iterate through all scene managers (one per preview)
    return surface?.sceneManagers?.mapNotNull { sceneManager ->
        if (sceneManager is LayoutlibSceneManager) {
            // 5. Get the render result
            val renderResult = sceneManager.renderResult
            
            // 6. Extract the image
            renderResult?.renderedImage?.copy
        } else null
    } ?: emptyList()
}
```

### Approach 2: Programmatic Rendering (Advanced)

For rendering previews programmatically without an open preview panel:

```kotlin
fun renderPreviewProgrammatically(
    project: Project,
    previewElement: ComposePreviewElementInstance<*>
): BufferedImage? {
    // This requires:
    // 1. Creating a virtual file system file for the preview
    // 2. Setting up an NlModel
    // 3. Creating a LayoutlibSceneManager
    // 4. Configuring the scene with preview settings
    // 5. Triggering render and waiting for completion
    // 
    // This is complex and requires deep integration with Android tooling
    // See IMPLEMENTATION_FROM_SOURCE.md for details
}
```

## Our Implementation

### Class: `AndroidPluginPreviewCapture`

Located at:
`src/main/kotlin/com/github/firebender/androidstudiocopilot/AndroidPluginPreviewCapture.kt`

This class handles all interaction with the Android plugin APIs:

#### Key Features:

1. **Graceful Degradation**
    - Uses reflection to access Android plugin classes
    - Catches `ClassNotFoundException` when Android plugin not available
    - Returns `null` to trigger fallback strategies

2. **Active Preview Capture**
   ```kotlin
   fun captureFromAndroidPlugin(previewFunction: PreviewFunction): BufferedImage?
   ```
    - Gets the ComposePreviewManager
    - Finds the scene manager for the specific preview
    - Extracts the rendered image

3. **Batch Capture**
   ```kotlin
   fun captureAllVisiblePreviews(): List<PreviewImageData>
   ```
    - Captures all currently visible/rendered previews
    - Useful for batch operations

### Class: `ComposePreviewCapture`

Located at: `src/main/kotlin/com/github/firebender/androidstudiocopilot/ComposePreviewCapture.kt`

This is the main API that uses multiple capture strategies:

1. **Strategy 1**: Android Plugin APIs (via `AndroidPluginPreviewCapture`)
2. **Strategy 2**: Screenshot from visible preview panels
3. **Strategy 3**: Enhanced placeholder with metadata

## Usage Example

### From an Action

```kotlin
class CapturePreviewAction : AnAction() {
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val psiFile = e.getData(CommonDataKeys.PSI_FILE) as? KtFile ?: return
        
        val capture = ComposePreviewCapture(project)
        val previews = capture.captureAllPreviews(psiFile)
        
        previews.forEach { preview ->
            println("Captured: ${preview.functionName}")
            // Save or process the preview.image
        }
    }
}
```

### From a Service

```kotlin
@Service(Service.Level.PROJECT)
class ComposePreviewService(
    private val project: Project,
    private val cs: CoroutineScope
) {
    private val capture = ComposePreviewCapture(project)
    
    fun captureCurrentFile() {
        cs.launch {
            val editor = FileEditorManager.getInstance(project).selectedTextEditor
            val psiFile = editor?.let { PsiDocumentManager.getInstance(project)
                .getPsiFile(it.document) }
            
            if (psiFile != null) {
                val previews = capture.captureAllPreviews(psiFile)
                // Process previews...
            }
        }
    }
}
```

## Testing

### When Android Plugin is Available

1. **Open Android Studio** (or IntelliJ IDEA with Android plugin)
2. **Open an Android project** with Compose
3. **Open the Compose Preview panel** (split mode)
4. **Trigger the capture action**
5. **Verify**: Should capture actual rendered images

### When Android Plugin is NOT Available

1. **Open plain IntelliJ IDEA** (without Android plugin)
2. **Open any Kotlin file** with `@Preview` annotations
3. **Trigger the capture action**
4. **Verify**: Should generate placeholder images with metadata

## Debugging

### Check if Android Plugin is Loaded

```kotlin
fun isAndroidPluginAvailable(): Boolean {
    return try {
        Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
        true
    } catch (e: ClassNotFoundException) {
        false
    }
}
```

### Enable Debug Logging

In `idea.log`, look for messages from `ComposePreviewCapture` and `AndroidPluginPreviewCapture`:

```
2024-11-16 14:05:45 INFO - ComposePreviewCapture - Found 3 previews in MainActivity.kt
2024-11-16 14:05:45 INFO - AndroidPluginPreviewCapture - ✓ Successfully captured preview via Android plugin: MyPreview
```

### Common Issues

1. **"Android plugin classes not found"**
    - Android plugin not installed or not enabled
    - Running in plain IntelliJ IDEA
    - Solution: Use Android Studio or install Android plugins

2. **"Preview representation not available"**
    - Preview panel not open
    - Solution: Open the preview panel first (split mode)

3. **"Scene manager not found for preview"**
    - Preview not rendered yet
    - Solution: Wait for preview to render, or trigger a build

## Next Steps

### TODO: Programmatic Rendering

To implement full programmatic rendering (without requiring preview panel to be open):

1. **Create PreviewElement instances** from PSI
    - Parse `@Preview` annotations
    - Build `SingleComposePreviewElementInstance` objects

2. **Set up rendering infrastructure**
    - Create virtual file system entry
    - Build `NlModel` for the preview
    - Create `LayoutlibSceneManager`

3. **Trigger render**
    - Configure scene with preview settings
    - Call `requestRenderAndWait()`
    - Extract `BufferedImage` from `RenderResult`

This is complex and requires deep understanding of the Android rendering pipeline. See the IntelliJ
Community source code:

- `android/compose-ide-plugin/src/` - Compose preview implementation
- `android-layoutlib/src/` - Layoutlib rendering

## References

- [IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/welcome.html)
- [Android Plugin Source Code](https://github.com/JetBrains/android) - Check the
  `compose-ide-plugin` directory
- [Layoutlib Documentation](https://cs.android.com/android-studio/platform/tools/adt/idea) - Android
  Studio source

## Conclusion

The Android plugin provides powerful APIs for working with Compose previews. Our implementation:

- ✅ Uses these APIs when available (Android Studio)
- ✅ Falls back gracefully when not available (IntelliJ IDEA)
- ✅ Provides a simple, unified API for capturing previews
- ⏳ TODO: Add programmatic rendering support

The current implementation works best when the preview panel is already open. Future enhancements
can add full programmatic rendering.
