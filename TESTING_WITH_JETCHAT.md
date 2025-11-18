# Testing Image Extraction with Jetchat Profile.kt

This guide shows you how to test the Compose Preview Capture plugin using the Jetchat sample app's Profile.kt file.

## Preview Functions in Profile.kt

The file contains **4 preview functions** you can test:

1. **`ConvPreviewLandscapeMeDefault`** - Landscape profile (640x360)
2. **`ConvPreviewPortraitMeDefault`** - Portrait profile - me (360x480)
3. **`ConvPreviewPortraitOtherDefault`** - Portrait profile - colleague (360x480)
4. **`ProfileFabPreview`** - Floating Action Button preview

## Setup Steps

### 1. Build the Plugin

```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew buildPlugin
```

The plugin ZIP will be at: `build/distributions/ComposePreviewCapture-0.12.18.zip`

### 2. Open Jetchat Project in Android Studio

**Option A: Run in Sandbox (Recommended for Testing)**

```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde
```

When Android Studio opens:
1. **File → Open**
2. Navigate to: `/Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat`
3. Click **OK**

**Option B: Install in Your Main Android Studio**

1. Open Android Studio
2. **Settings/Preferences → Plugins → ⚙️ → Install plugin from disk...**
3. Select: `build/distributions/ComposePreviewCapture-0.12.18.zip`
4. Restart Android Studio
5. Open the Jetchat project: `/Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat`

### 3. Navigate to Profile.kt

1. In Android Studio, open:
   ```
   app/src/main/java/com/example/compose/jetchat/profile/Profile.kt
   ```

2. You should see the preview functions at the bottom (lines 264-294)

### 4. Test Image Extraction

**Method 1: Right-Click Context Menu**

1. Right-click anywhere in the `Profile.kt` file
2. Select **"Capture Compose Preview for AI"**
3. The plugin will:
   - Find all 4 preview functions
   - Attempt to capture images for each
   - Save images to `/tmp/compose-previews/`
   - Send to AI agent (if configured)

**Method 2: Check Preview Panel**

1. Make sure the preview panel is visible (if available)
2. The plugin will try to capture from visible previews

### 5. Check Results

**Saved Images:**
```bash
ls -la /tmp/compose-previews/
```

You should see files like:
- `ConvPreviewLandscapeMeDefault.png`
- `ConvPreviewPortraitMeDefault.png`
- `ConvPreviewPortraitOtherDefault.png`
- `ProfileFabPreview.png`

**Check Logs:**
- **Help → Show Log in Finder/Explorer**
- Open `idea.log`
- Search for "ComposePreview" to see capture attempts

### 6. Expected Behavior

The plugin will try multiple strategies:

1. **First:** Try to use Android Studio's internal preview APIs (via reflection)
2. **Second:** Capture screenshot from visible preview panel
3. **Fallback:** Generate enhanced placeholder with preview metadata

**What to Look For:**

- ✅ **Success:** Real preview images captured
- ⚠️ **Partial:** Screenshot-based capture (if preview panel is visible)
- 📝 **Fallback:** Enhanced placeholder images with preview info

### 7. Troubleshooting

**No previews found:**
- Make sure the file is a Kotlin file (`.kt`)
- Verify `@Preview` annotations are present
- Check that functions are `@Composable`

**Images not captured:**
- Check logs for errors
- Try opening the preview panel manually first
- Verify Android Studio version matches (2025.1.3.7)

**Plugin not appearing:**
- Make sure plugin is installed/enabled
- Check **Settings/Preferences → Plugins**
- Restart Android Studio

## Quick Test Command

After opening Jetchat in Android Studio:

```bash
# In terminal, check if images were created
ls -lh /tmp/compose-previews/ 2>/dev/null || echo "No previews captured yet"
```

## Next Steps

Once you confirm image extraction works:

1. **Integrate with AI Agent** - Update `sendPreviewsToAI()` in `ComposePreviewService.kt`
2. **Test with different previews** - Try other files in Jetchat
3. **Improve capture quality** - Based on logs, implement better rendering strategies

