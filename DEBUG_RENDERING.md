# Debug: Why Are Placeholder Images Being Generated?

If you're seeing placeholder images instead of actual preview renders, it means all three capture strategies failed. Here's how to debug and fix it.

## Current Status

The plugin tries three strategies in order:
1. **Android Studio Preview APIs** (via reflection) - `tryCaptureViaPreviewAPI()`
2. **Screenshot from visible preview** - `tryCaptureFromVisiblePreview()`
3. **Enhanced placeholder** - `createEnhancedPlaceholderImage()` ← **You're here**

## Step 1: Check the Logs

The logs will tell you exactly why each strategy failed:

1. **Help → Show Log in Finder/Explorer**
2. Open `idea.log`
3. Search for:
   - `"Attempting to capture preview"`
   - `"Approach 1 failed"`
   - `"Approach 2 failed"`
   - `"Approach 3 failed"`
   - `"Failed to capture from visible preview"`
   - `"Exploring Android Studio Compose Preview APIs"`

## Step 2: Check Available APIs

The plugin runs `exploreAndroidStudioAPIs()` on startup. Check the logs for:

```
=== Exploring Android Studio Compose Preview APIs ===
✅ Class found: com.android.tools.idea.compose.preview.ComposePreviewManager
   📝 Method: ...
```

**What to look for:**
- ✅ **Class found** = API is available
- ❌ **Class not found** = API not available in your Android Studio version

## Step 3: Common Issues and Fixes

### Issue 1: APIs Not Found

**Symptom:** Logs show "Class not found" for all preview classes

**Possible causes:**
- Wrong Android Studio version
- Android plugins not loaded
- Running in IntelliJ IDEA instead of Android Studio

**Fix:**
1. Check `gradle.properties`:
   ```properties
   platformType=AI  # Must be AI (Android Studio), not IC (IntelliJ)
   platformVersion = 2025.1.3.7
   platformPlugins=org.jetbrains.android:253.20558.43,com.android.tools.design:253.20558.43
   ```

2. Verify you're running Android Studio (not IntelliJ IDEA)

3. Check Android plugins are enabled:
   - **Settings → Plugins**
   - Search for "Android"
   - Make sure "Android" plugin is enabled

### Issue 2: Methods Return Null

**Symptom:** APIs found but methods return null

**Check logs for:**
- `"Approach 1 failed: ..."`
- `"Approach 2 failed: ..."`
- `"Approach 3 failed: ..."`

**Fix:**
The placeholder methods need to be implemented. Check:
- `createPreviewElement()` - Currently returns `null`
- `renderPreviewElement()` - Currently returns `null`
- `createPreviewElementFromPSI()` - Currently returns `null`
- `renderPreviewElementDirect()` - Currently returns `null`

**See:** `QUICK_START_REAL_PREVIEWS.md` for implementation guide

### Issue 3: Screenshot Capture Fails

**Symptom:** `"Failed to capture from visible preview"`

**Possible causes:**
- Preview panel not visible
- Preview not rendered yet
- Component not found in editor

**Fix:**
1. Make sure preview panel is visible in Android Studio
2. Wait for preview to finish rendering (green checkmark)
3. Try manually opening the preview panel first

### Issue 4: Preview Element Creation Fails

**Symptom:** APIs found but can't create preview elements

**Check:**
- Method signatures in logs match what's in code
- Constructor parameters are correct
- Preview function has valid `@Preview` annotation

## Step 4: Implement Actual Rendering

Based on what APIs are available in your logs, implement the placeholder methods:

### If ComposePreviewManager is available:

```kotlin
private fun getComposePreviewManager(): Any? {
    return try {
        val managerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
        // Check logs for exact method signature
        val getInstanceMethod = managerClass.getMethod("getInstance", Project::class.java)
        getInstanceMethod.invoke(null, project)
    } catch (e: Exception) {
        log.debug("Failed to get ComposePreviewManager: ${e.message}")
        null
    }
}

private fun createPreviewElement(previewFunction: PreviewFunction): Any? {
    return try {
        // Check logs for exact class name and constructor
        val elementClass = Class.forName("com.android.tools.idea.compose.preview.SingleComposePreviewElementInstance")
        // Check logs for constructor parameters
        val constructor = elementClass.getConstructor(/* parameters from logs */)
        constructor.newInstance(/* arguments */)
    } catch (e: Exception) {
        log.debug("Failed to create preview element: ${e.message}")
        null
    }
}
```

### If ComposePreviewRepresentationProvider is available:

The existing methods should work, but verify method signatures match logs:
- `getPreviewRepresentationProvider()`
- `getPreviewRepresentation()`
- `getRenderedComponent()`

## Step 5: Test Incrementally

1. **Start with one approach** - Get Approach 1 working first
2. **Add logging** - Use `log.info()` to see what's happening
3. **Test with simple preview** - Use a basic `@Preview` function first
4. **Check each step** - Verify each method returns non-null

## Quick Debug Checklist

- [ ] Check logs for API exploration results
- [ ] Verify Android Studio (not IntelliJ IDEA)
- [ ] Check `gradle.properties` has correct platform settings
- [ ] Verify Android plugins are enabled
- [ ] Check preview panel is visible
- [ ] Look for error messages in logs
- [ ] Implement placeholder methods based on available APIs

## Next Steps

1. **Check the logs** - See what APIs are available
2. **Share the logs** - If you need help, share the API exploration output
3. **Implement based on logs** - Use the method signatures from logs
4. **Test incrementally** - Get one approach working first

## Reference Files

- `QUICK_START_REAL_PREVIEWS.md` - Step-by-step implementation guide
- `COMPOSE_PREVIEW_RENDERING_GUIDE.md` - Detailed technical guide
- `ComposePreviewCapture.kt` - Main implementation file

