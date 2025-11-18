# Quick Start: Implementing Real Compose Preview Rendering

## 🎯 Goal
Replace placeholder images with actual rendered Compose previews from Android Studio.

## ✅ What's Already Done

1. ✅ **API Exploration Method** - `exploreAndroidStudioAPIs()` in `ComposePreviewCapture.kt`
2. ✅ **Multi-Strategy Capture** - Three fallback approaches implemented
3. ✅ **Startup Integration** - Automatically runs API exploration on plugin start
4. ✅ **Enhanced Placeholder** - Better fallback with metadata

## 🚀 Step-by-Step Implementation

### Step 1: Run Plugin and Check Logs

```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
export PATH="/opt/homebrew/opt/openjdk@17/bin:$PATH"
./gradlew clean runIde
```

### Step 2: Find API Exploration Results

After Android Studio opens:

1. **Help** → **Show Log in Finder** (macOS) or **Show Log in Explorer** (Windows)
2. Open `idea.log`
3. Search for: `"Exploring Android Studio Compose Preview APIs"`
4. Look for lines starting with `✅ Class found:`

You'll see output like:
```
✅ Class found: com.android.tools.idea.compose.preview.ComposePreviewManager
   📝 Method: void init(Project)
   📝 Method: PreviewElement findPreviewElement(...)
   📝 Method: Component renderPreview(...)
```

### Step 3: Implement Based on Available APIs

Based on what you find in the logs, update the placeholder methods in `ComposePreviewCapture.kt`:

#### If `ComposePreviewManager` is available:

```kotlin
private fun getComposePreviewManager(): Any? {
    return try {
        val managerClass = Class.forName("com.android.tools.idea.compose.preview.ComposePreviewManager")
        val getInstanceMethod = managerClass.getMethod("getInstance", Project::class.java)
        getInstanceMethod.invoke(null, project)
    } catch (e: Exception) {
        null
    }
}

private fun renderPreviewElement(manager: Any?, previewElement: Any?): JComponent? {
    return try {
        // Use the actual method signature from logs
        val renderMethod = manager?.javaClass?.getMethod("renderPreview", /* types from logs */)
        renderMethod?.invoke(manager, previewElement) as? JComponent
    } catch (e: Exception) {
        null
    }
}
```

#### If `ComposePreviewRepresentation` is available:

The existing `getPreviewRepresentationProvider()` and `getRenderedComponent()` methods should work. Just verify the method signatures match what's in the logs.

### Step 4: Test the Implementation

1. Create a test Kotlin file with `@Preview` functions
2. Right-click → "Capture Compose Preview for AI"
3. Check if real previews are captured (not placeholders)
4. Check logs for success messages like: `✅ Captured via ComposePreviewManager`

## 📋 Current Implementation Status

### ✅ Working
- Preview discovery via PSI
- Parameter extraction
- API exploration
- Enhanced placeholders
- Multi-strategy fallback

### 🔄 Ready to Implement (Placeholders Exist)
- `createPreviewElement()` - Create preview element from PreviewFunction
- `renderPreviewElement()` - Render element to JComponent
- `createPreviewElementFromPSI()` - Create from PSI directly
- `renderPreviewElementDirect()` - Direct rendering

### 📝 What You Need to Do

1. **Run the plugin** and check logs for available APIs
2. **Update the placeholder methods** with actual API calls based on logs
3. **Test** with real Compose previews
4. **Iterate** based on what works

## 🔍 Key Methods to Update

All in `ComposePreviewCapture.kt`:

1. **`createPreviewElement()`** (line ~228)
   - Currently returns `null`
   - Should create a `SingleComposePreviewElementInstance` or similar
   - Check logs for constructor signatures

2. **`renderPreviewElement()`** (line ~265)
   - Currently returns `null`
   - Should call manager's render method
   - Check logs for method signatures

3. **`createPreviewElementFromPSI()`** (line ~247)
   - Currently returns `null`
   - Alternative approach using PSI directly
   - May use `ComposePreviewElementConstruction`

4. **`renderPreviewElementDirect()`** (line ~279)
   - Currently returns `null`
   - Direct rendering without manager

## 💡 Tips

1. **Start with Approach 1** (ComposePreviewRepresentationProvider) - it's most commonly available
2. **Use reflection safely** - all methods already have try-catch blocks
3. **Check method signatures carefully** - Android Studio APIs vary by version
4. **Log everything** - use `log.info()` to see what's happening
5. **Test incrementally** - get one approach working before trying others

## 🐛 Troubleshooting

### "Class not found" in logs
- Make sure you're running in **Android Studio** (not IntelliJ IDEA)
- Check `gradle.properties` has correct `platformType = AI`
- Verify Android plugins are loaded: `platformPlugins = org.jetbrains.android:...`

### Methods return null
- Check method signatures match exactly (parameter types, return types)
- Some methods may require additional setup (initialization, context)
- Try different approaches (1, 2, or 3)

### Preview renders but capture fails
- Component might not be visible yet - add a delay
- Component might be in a different container - check component hierarchy
- Try `captureComponent()` with different component bounds

## 📚 Reference

- `ARCHITECTURE_DIAGRAMS.md` - Full architecture visualization
- `COMPOSE_PREVIEW_CAPTURE.md` - Detailed technical documentation
- Android Studio source code (if you have access)

## 🎉 Success Criteria

You'll know it's working when:
- ✅ Logs show: `✅ Captured via ComposePreviewManager` (or similar)
- ✅ Images in `/tmp/compose-previews/` show actual UI (not placeholders)
- ✅ Preview parameters (width, height) are respected in captured images
- ✅ Multiple previews in same file all capture correctly

Good luck! 🚀
