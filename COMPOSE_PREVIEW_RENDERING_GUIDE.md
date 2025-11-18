# How to Implement Actual Compose Preview Rendering

## Overview

Currently, the code creates **placeholder images**. To capture actual rendered Compose previews, you
need to access Android Studio's internal preview rendering system.

## Three Approaches to Capture Real Previews

### Approach 1: Use ComposePreviewManager (Recommended but Complex)

This uses Android Studio's official preview system but requires accessing internal APIs.

#### Step 1: Find Available Classes

First, check what classes are available in your Android Studio version:

```kotlin
// Add this debug function to ComposePreviewCapture
fun debugAvailableClasses() {
    val classesToTry = listOf(
        "com.android.tools.idea.compose.preview.ComposePreviewManager",
        "com.android.tools.idea.compose.preview.ComposePreviewRepresentation",
        "com.android.tools.idea.compose.preview.PreviewElementProvider",
        "com.android.tools.idea.compose.preview.AnnotationFilePreviewElementFinder",
        "com.android.tools.idea.uibuilder.surface.NlDesignSurface",
        "com.android.tools.idea.common.surface.DesignSurface"
    )
    
    classesToTry.forEach { className ->
        try {
            val clazz = Class.forName(className)
            log.info("✅ Found class: $className")
            log.info("   Methods: ${clazz.methods.map { it.name }.distinct()}")
        } catch (e: ClassNotFoundException) {
            log.info("❌ Not found: $className")
        }
    }
}
```

#### Step 2: Access Preview Elements

Android Studio tracks previews as "PreviewElements". Here's how to get them:

```kotlin
private fun getPreviewElementsForFile(psiFile: PsiFile): List<Any> {
    return try {
        // Try to get the PreviewElementFinder
        val finderClass = Class.forName(
            "com.android.tools.idea.compose.preview.AnnotationFilePreviewElementFinder"
        )
        
        val getInstance = finderClass.getMethod("getInstance")
        val finder = getInstance.invoke(null)
        
        // Find preview elements in the file
        val findMethod = finderClass.getMethod(
            "findPreviewElements",
            PsiFile::class.java
        )
        
        val elements = findMethod.invoke(finder, psiFile)
        
        // This should return a collection of PreviewElement objects
        if (elements is Collection<*>) {
            elements.filterNotNull().toList()
        } else {
            emptyList()
        }
    } catch (e: Exception) {
        log.error("Failed to get preview elements", e)
        emptyList()
    }
}
```

#### Step 3: Request Preview Rendering

Once you have PreviewElements, request rendering:

```kotlin
private fun renderPreviewElement(previewElement: Any): BufferedImage? {
    return try {
        // Get ComposePreviewManager
        val managerClass = Class.forName(
            "com.android.tools.idea.compose.preview.ComposePreviewManager"
        )
        
        val getInstance = managerClass.getMethod("getInstance", Project::class.java)
        val manager = getInstance.invoke(null, project)
        
        // Request render for this preview element
        val renderMethod = managerClass.getMethod(
            "renderPreviewElement",
            previewElement.javaClass
        )
        
        val renderResult = renderMethod.invoke(manager, previewElement)
        
        // Extract the image from renderResult
        // This depends on what the renderMethod returns
        extractImageFromRenderResult(renderResult)
    } catch (e: Exception) {
        log.error("Failed to render preview element", e)
        null
    }
}
```

### Approach 2: Access Existing Preview Panel (Easier)

If a preview is already visible in Android Studio, you can capture it directly.

#### Implementation

```kotlin
private fun captureFromVisiblePreviewPanel(previewFunction: PreviewFunction): BufferedImage? {
    return try {
        // Find the preview tool window
        val toolWindowManager = ToolWindowManager.getInstance(project)
        val previewToolWindow = toolWindowManager.getToolWindow("Preview")
        
        if (previewToolWindow == null || !previewToolWindow.isVisible) {
            log.debug("Preview tool window not visible")
            return null
        }
        
        // Get the content component
        val contentManager = previewToolWindow.contentManager
        val content = contentManager.selectedContent ?: return null
        val component = content.component
        
        // Find the design surface within the preview panel
        val designSurface = findDesignSurface(component) ?: return null
        
        // Capture the design surface
        captureDesignSurface(designSurface)
    } catch (e: Exception) {
        log.error("Failed to capture from preview panel", e)
        null
    }
}

private fun findDesignSurface(component: java.awt.Component): JComponent? {
    if (component.javaClass.name.contains("DesignSurface")) {
        return component as? JComponent
    }
    
    if (component is java.awt.Container) {
        for (child in component.components) {
            val found = findDesignSurface(child)
            if (found != null) return found
        }
    }
    
    return null
}

private fun captureDesignSurface(surface: JComponent): BufferedImage {
    val width = surface.width
    val height = surface.height
    
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    val g2d = image.createGraphics()
    
    // Paint the component
    surface.paint(g2d)
    
    g2d.dispose()
    return image
}
```

### Approach 3: Use PixelCopy with Preview Window (Most Reliable)

This uses Android's PixelCopy API to capture the actual rendered pixels.

#### Implementation

```kotlin
private fun captureUsingPixelCopy(previewFunction: PreviewFunction): BufferedImage? {
    return try {
        // Find the preview window
        val window = findPreviewWindow() ?: return null
        
        // Get the bounds of the preview
        val bounds = getPreviewBounds(previewFunction) ?: return null
        
        // Create bitmap to hold the capture
        val image = BufferedImage(
            bounds.width,
            bounds.height,
            BufferedImage.TYPE_INT_ARGB
        )
        
        // Use PixelCopy if available (API 26+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val countDownLatch = CountDownLatch(1)
            var copyResult = PixelCopy.ERROR_UNKNOWN
            
            PixelCopy.request(
                window,
                bounds,
                image,
                { result ->
                    copyResult = result
                    countDownLatch.countDown()
                },
                Handler(Looper.getMainLooper())
            )
            
            // Wait for copy to complete (with timeout)
            val completed = countDownLatch.await(5, TimeUnit.SECONDS)
            
            if (completed && copyResult == PixelCopy.SUCCESS) {
                return image
            }
        }
        
        null
    } catch (e: Exception) {
        log.error("Failed to capture using PixelCopy", e)
        null
    }
}
```

## Practical Implementation Strategy

### Phase 1: Use Reflection to Explore APIs

Add this to your `ComposePreviewCapture` class:

```kotlin
/**
 * Debug method to explore available Android Studio APIs
 * Call this when the plugin loads to see what's available
 */
fun exploreAndroidStudioAPIs() {
    log.info("=== Exploring Android Studio Compose Preview APIs ===")
    
    // Classes to explore
    val classNames = listOf(
        "com.android.tools.idea.compose.preview.ComposePreviewManager",
        "com.android.tools.idea.compose.preview.ComposePreviewRepresentation",
        "com.android.tools.idea.compose.preview.PreviewElement",
        "com.android.tools.idea.compose.preview.AnnotationFilePreviewElementFinder",
        "com.android.tools.idea.uibuilder.surface.NlDesignSurface",
        "com.android.tools.idea.common.surface.DesignSurface",
        "com.android.tools.idea.compose.preview.ComposePreviewElementModelAdapter"
    )
    
    classNames.forEach { className ->
        try {
            val clazz = Class.forName(className)
            log.info("✅ Class found: $className")
            
            // Log all public methods
            clazz.methods
                .filter { java.lang.reflect.Modifier.isPublic(it.modifiers) }
                .forEach { method ->
                    val params = method.parameterTypes.joinToString(", ") { it.simpleName }
                    log.info("   Method: ${method.returnType.simpleName} ${method.name}($params)")
                }
                
            // Log all fields
            clazz.fields
                .filter { java.lang.reflect.Modifier.isPublic(it.modifiers) }
                .forEach { field ->
                    log.info("   Field: ${field.type.simpleName} ${field.name}")
                }
                
            log.info("") // blank line
        } catch (e: ClassNotFoundException) {
            log.info("❌ Class not found: $className")
        } catch (e: Exception) {
            log.warn("⚠️  Error exploring $className: ${e.message}")
        }
    }
}
```

### Phase 2: Find PreviewElements

Once you know the APIs, implement finding preview elements:

```kotlin
private fun findPreviewElementForFunction(
    previewFunction: PreviewFunction
): Any? {
    return try {
        val psiFile = previewFunction.psiElement.containingFile
        
        // Get all preview elements in the file
        val allElements = getPreviewElementsForFile(psiFile)
        
        // Find the one matching our function
        allElements.find { element ->
            try {
                // Preview elements have a method to get the composable method name
                val getNameMethod = element.javaClass.getMethod("getComposableMethodName")
                val elementName = getNameMethod.invoke(element) as? String
                elementName == previewFunction.name
            } catch (e: Exception) {
                false
            }
        }
    } catch (e: Exception) {
        log.error("Failed to find preview element", e)
        null
    }
}
```

### Phase 3: Render the Preview

```kotlin
private fun renderPreviewElementToImage(previewElement: Any): BufferedImage? {
    return try {
        // This is the tricky part - you need to trigger rendering
        // and wait for it to complete
        
        // Option A: If there's a render method
        val renderMethod = previewElement.javaClass.getMethod("render")
        val renderResult = renderMethod.invoke(previewElement)
        
        // Option B: Access the preview's visual component
        val getComponentMethod = previewElement.javaClass.getMethod("getComponent")
        val component = getComponentMethod.invoke(previewElement) as? JComponent
        
        if (component != null) {
            // Wait for component to be ready
            waitForComponentToRender(component)
            
            // Capture it
            return captureComponent(component)
        }
        
        null
    } catch (e: Exception) {
        log.error("Failed to render preview element", e)
        null
    }
}

private fun waitForComponentToRender(component: JComponent, timeoutMs: Long = 5000) {
    val startTime = System.currentTimeMillis()
    
    while (System.currentTimeMillis() - startTime < timeoutMs) {
        if (component.isVisible && 
            component.width > 0 && 
            component.height > 0 &&
            component.isValid) {
            // Give it a bit more time to finish rendering
            Thread.sleep(100)
            return
        }
        Thread.sleep(50)
    }
    
    log.warn("Timeout waiting for component to render")
}
```

## Complete Working Example

Here's a complete implementation you can use as a starting point:

```kotlin
private fun tryCaptureViaPreviewAPI(previewFunction: PreviewFunction): BufferedImage? {
    return try {
        log.info("Attempting API-based capture for ${previewFunction.name}")
        
        // Step 1: Find the preview element
        val previewElement = findPreviewElementForFunction(previewFunction)
        if (previewElement == null) {
            log.debug("Could not find preview element")
            return null
        }
        
        log.info("Found preview element: ${previewElement.javaClass.simpleName}")
        
        // Step 2: Get or create a preview representation
        val representation = getOrCreatePreviewRepresentation(previewElement)
        if (representation == null) {
            log.debug("Could not get preview representation")
            return null
        }
        
        // Step 3: Ensure preview is rendered
        ensurePreviewRendered(representation)
        
        // Step 4: Get the rendered component
        val component = getRenderedComponent(representation)
        if (component == null) {
            log.debug("Could not get rendered component")
            return null
        }
        
        // Step 5: Wait for rendering to complete
        waitForComponentToRender(component)
        
        // Step 6: Capture the component
        val image = captureComponent(component)
        log.info("Successfully captured preview via API")
        
        return image
    } catch (e: Exception) {
        log.debug("API-based capture failed: ${e.message}", e)
        null
    }
}
```

## Testing Your Implementation

### Test 1: Check API Availability

```kotlin
// In your plugin initialization
class ProjectStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        val capture = ComposePreviewCapture(project)
        capture.exploreAndroidStudioAPIs()
    }
}
```

Check the logs to see what's available.

### Test 2: Capture from Visible Preview

1. Open a file with `@Preview` in Android Studio
2. Make sure preview is visible (open Split mode or Preview panel)
3. Run your capture action
4. Should capture the visible preview

### Test 3: Full API Rendering

1. Have a preview function in a file
2. Preview doesn't need to be visible
3. Run capture action
4. Should programmatically render and capture

## Common Issues & Solutions

| Issue | Solution |
|-------|----------|
| ClassNotFoundException | Android Studio plugins not loaded - check platformPlugins in gradle.properties |
| NoSuchMethodException | API changed between versions - use reflection defensively |
| Preview not rendering | Project may not be built - trigger a build first |
| Component is null/empty | Wait longer for rendering, or check if preview has errors |
| PixelCopy fails | Need proper UI thread/handler setup |

## Next Steps

1. **Add the `exploreAndroidStudioAPIs()` method** to see what's available
2. **Run it in Android Studio** (not IntelliJ IDEA)
3. **Check logs** to see available classes and methods
4. **Implement based on available APIs**
5. **Test incrementally** - one method at a time

The key is to explore what's actually available in your Android Studio version and adapt the code
accordingly!
