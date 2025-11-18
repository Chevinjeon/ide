# Implementation Guide: Real Preview Rendering Based on Source Code

Based on the Android Studio source code in `intelli-j/intellij-community/android/`, here's how to implement actual preview rendering.

## Key Classes Found

### 1. Preview Elements
- **Location:** `android/preview-elements/src/com/android/tools/preview/`
- **Key Classes:**
  - `SingleComposePreviewElementInstance<T>` - Single preview element (no parameters)
  - `ComposePreviewElementInstance<T>` - Base class for preview elements
  - `ComposePreviewElementConstruction` - Helper to create preview elements from annotations

### 2. Preview Element Finder
- **Location:** `android/compose-designer/src/com/android/tools/idea/compose/preview/AnnotationFilePreviewElementFinder.kt`
- **Purpose:** Finds all `@Preview` annotated composable functions in a file

### 3. Preview Representation Provider
- **Location:** `android/compose-designer/src/com/android/tools/idea/compose/preview/ComposePreviewRepresentationProvider.kt`
- **Purpose:** Creates preview representations for files

## Implementation Steps

### Step 1: Create Preview Element from PreviewFunction

Based on `SingleComposePreviewElementInstance` constructor:

```kotlin
private fun createPreviewElement(previewFunction: PreviewFunction): Any? {
    return try {
        val elementClass = Class.forName("com.android.tools.preview.SingleComposePreviewElementInstance")
        
        // Get method FQN (fully qualified name)
        val methodFqn = getMethodFQN(previewFunction)
        
        // Create PreviewDisplaySettings
        val displaySettingsClass = Class.forName("com.android.tools.preview.PreviewDisplaySettings")
        val displaySettingsConstructor = displaySettingsClass.getConstructor(
            String::class.java,      // name
            String::class.java,      // baseName
            String::class.java,      // parameterName (nullable)
            String::class.java,      // group (nullable)
            Boolean::class.java,     // showDecoration
            Boolean::class.java,     // showBackground
            String::class.java,      // backgroundColor (nullable)
            Class.forName("com.android.tools.preview.DisplayPositioning"), // displayPositioning
            String::class.java,      // organizationGroup
            String::class.java       // organizationName (nullable)
        )
        
        val displayPositioningEnum = Class.forName("com.android.tools.preview.DisplayPositioning")
        val normalPositioning = displayPositioningEnum.getEnumConstants()[1] // NORMAL
        
        val displaySettings = displaySettingsConstructor.newInstance(
            previewFunction.parameters.name ?: previewFunction.name,  // name
            previewFunction.name,                                     // baseName
            null,                                                     // parameterName
            previewFunction.parameters.group,                         // group
            previewFunction.parameters.showSystemUi,                 // showDecoration
            previewFunction.parameters.showBackground,                // showBackground
            null,                                                     // backgroundColor
            normalPositioning,                                        // displayPositioning
            methodFqn,                                                // organizationGroup
            previewFunction.name                                      // organizationName
        )
        
        // Create PreviewConfiguration
        val configClass = Class.forName("com.android.tools.preview.PreviewConfiguration")
        val configMethod = configClass.getMethod("cleanAndGet")
        val configuration = configMethod.invoke(null)
        
        // Create SingleComposePreviewElementInstance
        val constructor = elementClass.getConstructor(
            String::class.java,      // methodFqn
            displaySettingsClass,    // displaySettings
            Any::class.java,         // previewElementDefinition (nullable)
            Any::class.java,        // previewBody (nullable)
            configClass              // configuration
        )
        
        constructor.newInstance(
            methodFqn,
            displaySettings,
            previewFunction.psiElement,  // previewElementDefinition
            previewFunction.psiElement,  // previewBody
            configuration
        )
    } catch (e: Exception) {
        log.debug("Failed to create preview element: ${e.message}")
        null
    }
}
```

### Step 2: Use AnnotationFilePreviewElementFinder

Instead of manually creating elements, use the finder:

```kotlin
private fun findPreviewElementsUsingFinder(psiFile: PsiFile): List<Any>? {
    return try {
        val finderClass = Class.forName("com.android.tools.idea.compose.preview.AnnotationFilePreviewElementFinder")
        val findMethod = finderClass.getMethod(
            "findPreviewElements",
            Project::class.java,
            VirtualFile::class.java
        )
        
        // This is a suspend function, so we need to handle it properly
        // In practice, you might need to use coroutines or runBlocking
        val result = runBlocking {
            findMethod.invoke(finderClass, project, psiFile.virtualFile) as? Collection<*>
        }
        
        result?.toList() ?: emptyList()
    } catch (e: Exception) {
        log.debug("Failed to find preview elements: ${e.message}")
        null
    }
}
```

### Step 3: Get Preview Representation

Use `ComposePreviewRepresentationProvider`:

```kotlin
private fun getPreviewRepresentation(psiFile: PsiFile): Any? {
    return try {
        val providerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewRepresentationProvider")
        val providerConstructor = providerClass.getConstructor()
        val provider = providerConstructor.newInstance()
        
        // createRepresentation is a suspend function
        val createMethod = providerClass.getMethod(
            "createRepresentation",
            PsiFile::class.java
        )
        
        runBlocking {
            createMethod.invoke(provider, psiFile)
        }
    } catch (e: Exception) {
        log.debug("Failed to get preview representation: ${e.message}")
        null
    }
}
```

### Step 4: Render Preview Element

The preview elements have a `toPreviewXml()` method that generates XML. You need to render this XML:

```kotlin
private fun renderPreviewElement(previewElement: Any?): JComponent? {
    return try {
        // Get the XML from preview element
        val toPreviewXmlMethod = previewElement?.javaClass?.getMethod("toPreviewXml")
        val xmlBuilder = toPreviewXmlMethod?.invoke(previewElement)
        
        // The XML builder has methods to get the XML string
        // Then you need to use RenderService to render it
        // This is complex and requires the rendering infrastructure
        
        // Alternative: Use DesignSurface to render
        // This is what ComposePreviewRepresentation does internally
        
        null // Placeholder - actual rendering requires DesignSurface setup
    } catch (e: Exception) {
        log.debug("Failed to render preview element: ${e.message}")
        null
    }
}
```

## Key Insights from Source Code

### 1. Preview Element Structure

```kotlin
SingleComposePreviewElementInstance(
    methodFqn: String,                    // Fully qualified method name
    displaySettings: PreviewDisplaySettings,
    previewElementDefinition: T?,        // PSI element (annotation)
    previewBody: T?,                     // PSI element (composable function)
    configuration: PreviewConfiguration
)
```

### 2. Method FQN Format

For top-level functions in Kotlin:
- Package: `com.example.compose.jetchat.profile`
- File: `Profile.kt`
- Generated class: `ProfileKt`
- Method: `ConvPreviewLandscapeMeDefault`
- FQN: `com.example.compose.jetchat.profile.ProfileKt.ConvPreviewLandscapeMeDefault`

### 3. Preview XML Generation

Preview elements have `toPreviewXml()` that creates XML like:
```xml
<androidx.compose.ui.tooling.ComposeViewAdapter
    android:layout_width="640dp"
    android:layout_height="360dp"
    tools:composableName="com.example.compose.jetchat.profile.ProfileKt.ConvPreviewLandscapeMeDefault" />
```

### 4. Rendering Complexity

Actual rendering requires:
- `DesignSurface` - The preview surface
- `RenderService` - The rendering service
- `SceneView` - The view that displays the render
- Build system integration - To compile and load classes

This is why screenshot-based capture is often more practical!

## Recommended Approach

Given the complexity of the rendering infrastructure, **the screenshot-based approach (Strategy 2) is more practical**:

1. **Wait for preview to render** in the visible preview panel
2. **Find the preview component** in the UI hierarchy
3. **Capture it as an image** using `captureComponent()`

This avoids the complexity of setting up the entire rendering infrastructure.

## Alternative: Use Preview Representation

If you can get a `ComposePreviewRepresentation`, it has access to the `DesignSurface` which can render previews. But accessing it requires the representation to be active/visible.

## Next Steps

1. **Implement `createPreviewElement()`** using the `SingleComposePreviewElementInstance` pattern above
2. **Test with simple previews** first
3. **Use screenshot approach** for actual capture (more reliable)
4. **Check logs** to see what's actually available in your Android Studio version

## Files to Reference

- `android/preview-elements/src/com/android/tools/preview/ComposePreviewElement.kt`
- `android/preview-elements/src/com/android/tools/preview/ComposePreviewElementConstruction.kt`
- `android/compose-designer/src/com/android/tools/idea/compose/preview/AnnotationFilePreviewElementFinder.kt`
- `android/compose-designer/src/com/android/tools/idea/compose/preview/ComposePreviewRepresentationProvider.kt`

