# Android Studio Compose Preview API Documentation Sources

## ⚠️ Important Note

**Android Studio's Compose Preview APIs are internal and not publicly documented.** They are part of Android Studio's internal implementation and not part of the public IntelliJ Platform API.

## Why This Matters

The classes like:
- `com.android.tools.idea.compose.preview.ComposePreviewManager`
- `com.android.tools.idea.compose.preview.ComposePreviewRepresentationProvider`
- `com.android.tools.idea.compose.preview.PreviewElement`

Are **internal APIs** that:
- ❌ Are not in public documentation
- ❌ Can change between Android Studio versions
- ❌ Require reflection to access
- ✅ Are what the plugin's `exploreAndroidStudioAPIs()` method discovers

## Documentation Sources

### 1. IntelliJ Platform Plugin Development

**Official Documentation:**
- [IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/welcome.html)
- [Plugin Development Guide](https://plugins.jetbrains.com/docs/intellij/getting-started.html)
- [Actions and Menus](https://plugins.jetbrains.com/docs/intellij/basic-action-system.html)

**Note:** These don't cover Android Studio-specific APIs.

### 2. Android Studio Source Code

**Best Source for Internal APIs:**
- [Android Studio Source Code (AOSP)](https://cs.android.com/android-studio)
- Search for: `ComposePreviewManager`, `ComposePreviewRepresentationProvider`
- Location: `tools/adt/idea/android/src/com/android/tools/idea/compose/preview/`

**How to Access:**
1. Go to: https://cs.android.com/android-studio
2. Search for class names like: `ComposePreviewManager`
3. Browse the source code to understand APIs

### 3. IntelliJ Community Source

**For Base Platform APIs:**
- [IntelliJ IDEA Community Edition Source](https://github.com/JetBrains/intellij-community)
- Search for: `ComposePreview`, `PreviewElement`
- Location: `plugins/android/src/com/android/tools/idea/compose/preview/`

### 4. Reflection-Based Discovery

**What the Plugin Does:**
The plugin's `exploreAndroidStudioAPIs()` method uses reflection to discover available APIs at runtime. This is the most reliable way since:
- APIs vary by Android Studio version
- Internal APIs aren't documented
- Reflection shows what's actually available

**Check Your Logs:**
1. Run the plugin
2. Check `idea.log` for API exploration output
3. Use the discovered method signatures

## Recommended Approach

### Step 1: Use Reflection Discovery (Current Implementation)

The plugin already does this with `exploreAndroidStudioAPIs()`. Check your logs to see what's available.

### Step 2: Browse Source Code

1. Go to: https://cs.android.com/android-studio
2. Search for: `ComposePreviewManager`
3. Look at:
   - Class definition
   - Method signatures
   - Constructor parameters
   - Usage examples

### Step 3: Use Decompiled Classes

If you have Android Studio installed, you can:
1. Find the JAR files in Android Studio installation
2. Decompile classes to see method signatures
3. Use those signatures in your reflection code

### Step 4: Check Android Studio Version

Different versions have different APIs:
- Check your `gradle.properties`: `platformVersion = 2025.1.3.7`
- Search source code for that specific version
- APIs may have changed between versions

## Alternative: Screenshot-Based Approach

Since internal APIs are unreliable, consider:
1. **Screenshot from Preview Panel** - Already implemented as fallback
2. **Wait for Preview to Render** - Then capture the visible component
3. **Use Design Surface APIs** - If available

## Useful Search Terms

When searching source code:
- `ComposePreviewManager`
- `ComposePreviewRepresentation`
- `PreviewElement`
- `SingleComposePreviewElementInstance`
- `ComposePreviewElementConstruction`
- `PreviewRenderService`

## Example: Finding API in Source

1. Go to: https://cs.android.com/android-studio
2. Search: `ComposePreviewManager`
3. Click on the class
4. Look at:
   - Public methods
   - Constructor signatures
   - Return types
   - Parameter types

Then use those in your reflection code:

```kotlin
val managerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
val getInstanceMethod = managerClass.getMethod("getInstance", Project::class.java)
val manager = getInstanceMethod.invoke(null, project)
```

## Next Steps

1. **Check your logs** - See what `exploreAndroidStudioAPIs()` found
2. **Browse source code** - https://cs.android.com/android-studio
3. **Implement based on discovered APIs** - Use reflection with correct signatures
4. **Test incrementally** - Get one approach working first

## Resources

- [IntelliJ Platform Plugin Development](https://plugins.jetbrains.com/docs/intellij/welcome.html)
- [Android Studio Source Code](https://cs.android.com/android-studio)
- [IntelliJ Community Source](https://github.com/JetBrains/intellij-community)
- Your plugin's `QUICK_START_REAL_PREVIEWS.md` - Implementation guide

