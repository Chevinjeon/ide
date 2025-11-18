# Alternative Compose Preview API - Research Findings

## Summary

After searching the IntelliJ Community source code and online resources, I found an alternative API that can render Compose previews **without requiring scene managers**.

## Key Finding: `renderPreviewElement` Function

**Location:** `/android/compose-designer/testSrc/com/android/tools/idea/compose/gradle/renderer/PreviewElementRenderer.kt`

### Function Signature

```kotlin
fun renderPreviewElement(
  facet: AndroidFacet,
  originFile: VirtualFile,
  previewElement: PsiComposePreviewElementInstance,
): CompletableFuture<BufferedImage?>
```

### How It Works

1. Takes a `PsiComposePreviewElementInstance` (the preview element to render)
2. Creates a `RenderTask` directly without needing scene managers
3. Returns a `CompletableFuture<BufferedImage?>` with the rendered image
4. **Does NOT require the preview panel to be visible**

### Example Usage (from test code)

```kotlin
val facet = projectRule.androidFacet(":app")
val mainActivityFile = facet.virtualFile("src/main/java/google/simpleapplication/MainActivity.kt")
val image = renderPreviewElement(
    facet,
    mainActivityFile,
    SingleComposePreviewElementInstance.forTesting(
        "google.simpleapplication.MainActivityKt.DefaultPreview"
    ),
).get() // Returns BufferedImage?
```

## Alternative: `renderPreviewElementForResult`

For more control, there's also:

```kotlin
fun renderPreviewElementForResult(
  facet: AndroidFacet,
  originFile: VirtualFile,
  previewElement: PsiComposePreviewElementInstance,
  privateClassLoader: Boolean = false,
  useLayoutScanner: Boolean = false,
  customViewInfoParser: ((Any) -> List<ViewInfo>)? = null,
  executor: Executor = AppExecutorUtil.getAppExecutorService(),
): RenderFutureForTests<RenderResult?>
```

This returns a `RenderResult` which contains more information, including:
- `renderedImage.copy` - The BufferedImage
- Error information
- Render status

## Important Notes

1. **Test Source Location**: These functions are in `testSrc`, which means they might be test-only APIs. However, the underlying rendering infrastructure they use should be available.

2. **Required Classes**:
   - `PsiComposePreviewElementInstance` - Wrapper for preview elements
   - `AndroidFacet` - Android module facet
   - `ComposeAdapterLightVirtualFile` - Virtual file for rendering

3. **Dependencies**: These functions use:
   - `createRenderTaskFutureForTest` - Creates render tasks
   - `RenderTask.render()` - Actually renders the preview
   - `RenderResult.renderedImage.copy` - Extracts the BufferedImage

## Implementation Strategy

### Option 1: Use the Test API (if accessible)
If the test APIs are available at runtime, we can use them directly via reflection.

### Option 2: Replicate the Logic
We can replicate the logic from `renderPreviewElement`:
1. Create a `ComposeAdapterLightVirtualFile` from the preview element
2. Use `createRenderTaskFutureForTest` (or find production equivalent)
3. Call `render()` on the RenderTask
4. Extract `renderedImage.copy` from the RenderResult

### Option 3: Find Production Equivalent
Search for production versions of these functions in the main source code.

## Next Steps

1. **Check if test APIs are accessible**: Try to access `renderPreviewElement` via reflection
2. **Find production equivalents**: Search for similar functions in `src/` (not `testSrc/`)
3. **Implement using underlying APIs**: Use `RenderTask` and `RenderResult` directly

## Related Files to Investigate

- `/android/compose-designer/src/com/android/tools/idea/compose/` - Main source code
- `/android/compose-designer/src/com/android/tools/idea/compose/preview/` - Preview-related code
- `/android/compose-designer/src/com/android/tools/idea/compose/PsiComposePreviewElementInstance.kt` - Preview element wrapper

## Advantages Over Current Approach

1. ✅ **No scene managers required** - Works without preview panel being visible
2. ✅ **Direct rendering** - Renders previews programmatically
3. ✅ **Returns BufferedImage directly** - No need to extract from scene managers
4. ✅ **Asynchronous** - Uses CompletableFuture for non-blocking rendering
5. ✅ **Higher quality** - Uses the same rendering pipeline as Android Studio

## Potential Challenges

1. ⚠️ **Test-only API** - May not be available in production builds
2. ⚠️ **Reflection required** - Need to access internal APIs
3. ⚠️ **Class loading** - May need to handle class loading carefully
4. ⚠️ **Version compatibility** - APIs may change between Android Studio versions

