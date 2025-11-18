# Source Code Findings: Android Studio Compose Preview APIs

## What I Found in `intelli-j/intellij-community/android/`

### Key Classes and Their Locations

1. **Preview Elements** (`android/preview-elements/`)
   - `SingleComposePreviewElementInstance<T>` - Single preview (no parameters)
   - `ComposePreviewElementInstance<T>` - Base class
   - `PreviewConfiguration` - Configuration for rendering
   - `PreviewDisplaySettings` - Display settings

2. **Preview Element Finder** (`android/compose-designer/`)
   - `AnnotationFilePreviewElementFinder` - Finds `@Preview` functions in files
   - `ComposePreviewRepresentationProvider` - Creates preview representations

3. **Preview Manager** (`android/compose-designer/`)
   - `ComposePreviewManager` (interface) - Manages preview state
   - Implementation classes in tests

## Key Insights

### 1. Preview Element Creation

From `SingleComposePreviewElementInstance` constructor:
```kotlin
SingleComposePreviewElementInstance(
    methodFqn: String,                    // Fully qualified method name
    displaySettings: PreviewDisplaySettings,
    previewElementDefinition: T?,         // PSI element (annotation)
    previewBody: T?,                      // PSI element (composable function)
    configuration: PreviewConfiguration
)
```

### 2. PreviewConfiguration Creation

From source code:
```kotlin
PreviewConfiguration.cleanAndGet(
    apiLevel: Int? = null,
    width: Int? = null,
    height: Int? = null,
    locale: String? = null,
    fontScale: Float? = null,
    uiMode: Int? = null,
    device: String? = null,
    wallpaper: Int? = null,
    imageTransformation: Consumer<BufferedImage>? = null
)
```

### 3. Method FQN Format

For top-level Kotlin functions:
- Package: `com.example.compose.jetchat.profile`
- File: `Profile.kt` → Class: `ProfileKt`
- Method: `ConvPreviewLandscapeMeDefault`
- FQN: `com.example.compose.jetchat.profile.ProfileKt.ConvPreviewLandscapeMeDefault`

## Implementation Status

✅ **Updated:** `createPreviewElement()` now uses correct constructor based on source code
✅ **Fixed:** Compilation errors resolved
✅ **Added:** `sendPreviewsToAI()` method

## Focus: Screenshot-Based Capture

Since you mentioned the plugin should **just take screenshots**, the screenshot approach (Strategy 2) is the most practical:

1. **Wait for preview to render** in the visible preview panel
2. **Find the preview component** in the UI hierarchy  
3. **Capture it as PNG** using `captureComponent()`

This avoids the complexity of setting up the entire rendering infrastructure.

## Next Steps

1. **Improve screenshot capture** - Make `tryCaptureFromVisiblePreview()` more robust
2. **Wait for preview to finish rendering** - Add polling/wait logic
3. **Better component finding** - Improve `findPreviewPanelInEditor()`

The programmatic rendering approach (Strategy 1) is complex and requires the full DesignSurface infrastructure. Screenshot capture is simpler and more reliable.

