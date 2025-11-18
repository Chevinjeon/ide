# Compose Preview Image Extraction - Implementation Summary

## Project Overview

**Firebender** is an AI-powered coding assistant plugin for Android Studio. This implementation adds
the ability to extract images from Jetpack Compose `@Preview` functions and send them to an AI agent
for processing.

## What Was Built

### 1. Service Layer

**File:** `src/main/kotlin/com/github/firebender/androidstudiocopilot/ComposePreviewService.kt`

A project-level service that:

- Manages preview capture lifecycle
- Handles async operations with coroutines
- Provides image saving utilities
- Defines data structures for previews

**Key Classes:**

- `ComposePreviewService`: Main service coordinator
- `PreviewFunction`: Represents a @Preview annotated function
- `PreviewParameters`: Stores preview configuration
- `PreviewImageData`: Captured image with metadata

### 2. Capture Logic

**File:** `src/main/kotlin/com/github/firebender/androidstudiocopilot/ComposePreviewCapture.kt`

Implements the core preview finding and capture logic:

- PSI traversal to locate `@Preview` and `@Composable` annotations
- Parameter extraction from preview annotations
- Placeholder image generation (temporary)
- Base64 encoding for AI transmission

**Key Methods:**

- `findPreviewsInFile()`: Finds all previews in a Kotlin file
- `capturePreviewImage()`: Captures a single preview (placeholder currently)
- `captureAllPreviews()`: Batch captures all previews
- `BufferedImage.toBase64()`: Converts image to base64 string

### 3. User Interface

**File:**
`src/main/kotlin/com/github/firebender/androidstudiocopilot/actions/CapturePreviewAction.kt`

IntelliJ action providing user access:

- Context menu item: "Capture Compose Preview for AI"
- Async execution with progress feedback
- Error handling and user notifications
- Temporary image storage

### 4. Documentation

Created comprehensive documentation:

- `COMPOSE_PREVIEW_CAPTURE.md`: Technical architecture and usage
- `NEXT_STEPS_COMPOSE_PREVIEW.md`: Implementation roadmap
- `COMPOSE_PREVIEW_SUMMARY.md`: This summary

## Current State

### ✅ Completed

- [x] Service infrastructure
- [x] PSI-based preview function finding
- [x] Preview parameter extraction
- [x] Plugin action registration
- [x] Basic image handling utilities
- [x] Documentation and examples

### 🔄 In Progress (Placeholder Implementation)

- [ ] Actual preview rendering (currently generates placeholders)
- [ ] Integration with Android Studio's preview system

### ⏳ Not Yet Started

- [ ] AI agent integration
- [ ] Automated preview monitoring
- [ ] Screenshot comparison/diff analysis
- [ ] Comprehensive testing

## Technical Approach

### Preview Discovery

Uses IntelliJ's PSI (Program Structure Interface) to analyze Kotlin code:

```kotlin
// Find all functions in file
PsiTreeUtil.findChildrenOfType(psiFile, KtNamedFunction::class.java)
    .filter { hasPreviewAnnotation(it) && hasComposableAnnotation(it) }
```

### Parameter Extraction

Reads annotation values:

```kotlin
@Preview(
    name = "Phone",
    widthDp = 400,
    heightDp = 800,
    showSystemUi = true
)
```

Becomes:

```kotlin
PreviewParameters(
    name = "Phone",
    widthDp = 400,
    heightDp = 800,
    showSystemUi = true
)
```

### Image Capture (Future)

Two potential approaches identified:

1. **Android Studio API** (preferred):
    - Use `ComposePreviewManager`
    - Leverage existing rendering infrastructure
    - Most accurate results

2. **Screenshot-based**:
    - Capture from visible preview panel
    - Use `PixelCopy` API
    - Simpler but requires visibility

## How to Use

### For End Users

1. Open a Kotlin file with `@Preview` functions
2. Right-click in editor
3. Select "Capture Compose Preview for AI"
4. Images are captured and saved to temp directory
5. (Future) Automatically sent to AI agent for analysis

### For Developers

```kotlin
// Get service instance
val service = project.service<ComposePreviewService>()

// Find previews
val capture = ComposePreviewCapture(project)
val previews = capture.findPreviewsInFile(psiFile)

// Capture images
val imageData = capture.captureAllPreviews(psiFile)

// Process results
imageData.forEach { data ->
    println("Captured: ${data.functionName}")
    service.savePreviewImage(data.image, "/path/to/output.png")
}
```

## Next Steps (Priority Order)

### 1. Implement Real Preview Rendering

**Effort:** High | **Impact:** Critical

Research and implement actual preview capture using Android Studio APIs:

- Investigate `ComposePreviewManager` and related classes
- Implement async rendering with proper wait mechanisms
- Handle various preview configurations
- Test with different Compose versions

**Resources:**

- Android Studio source code
- `com.android.tools.idea.compose.preview` package
- HotPreview plugin implementation

### 2. AI Agent Integration

**Effort:** Medium | **Impact:** High

Connect captured images to Firebender's existing AI system:

- Send images with appropriate prompts
- Handle multi-image conversations
- Implement feedback loop
- Add UI for AI responses

### 3. Enhanced Features

**Effort:** Medium | **Impact:** Medium

Add advanced capabilities:

- Auto-monitoring of preview changes
- Preview diff analysis between commits
- Batch processing for entire projects
- Screenshot comparison testing

### 4. Testing & Refinement

**Effort:** Medium | **Impact:** High

Ensure robustness:

- Unit tests for PSI analysis
- Integration tests for capture flow
- Performance optimization
- Error handling improvements

## Integration Points

### With Existing Firebender Features

**Chat System:**

```kotlin
// Send captured previews to chat
chatService.sendMessageWithImages(
    prompt = "Analyze these UI previews",
    images = previewData.map { it.image }
)
```

**Agent Tools:**

```kotlin
@Tool(name = "capture_preview")
fun capturePreview(fileName: String): String {
    // Agent can capture previews on demand
}
```

**Background Agents:**

```kotlin
// Let background agents analyze UI automatically
backgroundAgent.on("file_change") {
    if (hasPreviewChanges(file)) {
        captureAndAnalyzePreviews(file)
    }
}
```

## Potential Use Cases

### 1. Automated UI Review

AI analyzes previews and provides feedback:

- "This button may be too small for touch targets"
- "Consider adding more padding between elements"
- "Text contrast ratio may not meet accessibility standards"

### 2. Design System Compliance

Check if components follow design guidelines:

- "Button style doesn't match Material Design specs"
- "Colors don't match the defined theme"
- "Typography differs from design system"

### 3. Regression Detection

Compare previews across commits:

- "Warning: UI changed significantly in commit abc123"
- "Layout broke on tablet configuration"
- "Dark mode rendering issues detected"

### 4. Cross-Platform Consistency

Verify UI looks consistent across configurations:

- Phone vs Tablet
- Light vs Dark mode
- Different font scales
- Various screen densities

## Technical Challenges

### 1. Preview Rendering

**Challenge:** Android Studio's preview system isn't fully public API

**Solutions:**

- Use reflection to access internal APIs
- Leverage IntelliJ's extension points
- Alternative: Screenshot-based capture

### 2. Async Rendering

**Challenge:** Previews take time to render

**Solutions:**

- Implement proper wait mechanisms
- Use completion callbacks
- Show progress indicators

### 3. Resource Loading

**Challenge:** Previews need compiled code and resources

**Solutions:**

- Ensure project is built
- Handle missing resources gracefully
- Provide clear error messages

### 4. Performance

**Challenge:** Capturing many previews can be slow

**Solutions:**

- Parallel processing where possible
- Cache rendered previews
- Allow selective capture

## References & Resources

### Official Documentation

- [Compose Preview Screenshot Testing](https://developer.android.com/studio/preview/compose-screenshot-testing)
- [IntelliJ Plugin Development](https://plugins.jetbrains.com/docs/intellij/welcome.html)
- [PSI Documentation](https://plugins.jetbrains.com/docs/intellij/psi.html)

### Similar Projects

- [HotPreview for Multiplatform](https://github.com/timo-drick/Multiplatform-Preview)
- [SmartToolFactory Compose-Screenshot](https://github.com/SmartToolFactory/Compose-Screenshot)
- [Android Screenshot Testing Playground](https://github.com/sergio-sastre/Android-screenshot-testing-playground)

### Community Resources

- [Stack Overflow: Jetpack Compose Screenshots](https://stackoverflow.com/questions/63861095/jetpack-compose-take-screenshot-of-composable-function)
- [Medium: Create Bitmaps from Composables](https://medium.com/@johannblake/create-bitmaps-from-jetpack-composables-bdb2c95db51)

## Success Metrics

**Phase 1 (Current):**

- ✅ Find @Preview functions: **DONE**
- ✅ Extract parameters: **DONE**
- ✅ Basic infrastructure: **DONE**

**Phase 2 (Next):**

- 🎯 Render actual previews
- 🎯 Capture high-quality images
- 🎯 Send to AI agent

**Phase 3 (Future):**

- 🎯 Automated monitoring
- 🎯 Diff analysis
- 🎯 Integration tests
- 🎯 Production-ready

## Conclusion

This implementation provides a **solid foundation** for Compose preview image extraction in
Firebender. The core architecture is in place, with clear paths for completing the rendering
implementation and AI integration.

**Key Strengths:**

- Clean, modular architecture
- Follows IntelliJ plugin best practices
- Comprehensive documentation
- Clear implementation roadmap

**Next Critical Step:**
Implement actual preview rendering by researching Android Studio's internal preview APIs or
implementing a screenshot-based approach.

This feature will significantly enhance Firebender's capabilities for Android UI development! 🔥

---

**Questions or Need Help?**

- Check the detailed documentation in `COMPOSE_PREVIEW_CAPTURE.md`
- Follow the roadmap in `NEXT_STEPS_COMPOSE_PREVIEW.md`
- Review IntelliJ logs for debugging
- Test with simple previews first
