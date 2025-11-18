# How to Use Compose Preview Capture Plugin

## Installation

### Option 1: Sandbox IDE (Recommended for Testing)
```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde
```

### Option 2: Install in Your Main Android Studio
1. Build the plugin:
   ```bash
   ./gradlew buildPlugin
   ```

2. Install from disk:
   - **Settings/Preferences → Plugins → ⚙️ → Install plugin from disk...**
   - Select: `build/distributions/ComposePreviewCapture-0.12.18.zip`
   - Restart Android Studio

## How to Interact with the Plugin

### Method 1: Right-Click Context Menu (Easiest)

1. **Open a Kotlin file** with `@Preview` annotated Compose functions
   - Example: `Profile.kt` in Jetchat project

2. **Right-click anywhere in the file**

3. **Select "Capture Compose Preview for AI"** from the context menu

4. The plugin will:
   - Find all `@Preview` functions
   - Capture images for each preview
   - Save to `/tmp/compose-previews/`
   - Send to AI agent (if configured)
   - Show a success message

### Method 2: Keyboard Shortcut (Best for Keyboard-Only Users)

1. **Open a Kotlin file** with previews

2. **Press `Ctrl+Alt+P`** (Windows/Linux) or **`Ctrl+Alt+P`** (macOS)

3. The capture process starts automatically

**This is the fastest method and works without mouse or right-click!**

### Method 3: Tools Menu (Keyboard Navigation)

**Using Keyboard Only:**
1. Press **`Alt`** (Windows/Linux) or **`Ctrl+F2`** (macOS) to focus menu bar
2. Press **`T`** to open Tools menu
3. Use arrow keys to navigate to **"Capture Compose Preview for AI"**
4. Press **Enter** to execute

**Using Mouse:**
1. **Tools → Capture Compose Preview for AI**

### Method 4: Main Menu Bar (Keyboard Navigation)

**Using Keyboard Only:**
1. Press **`Alt`** (Windows/Linux) or **`Ctrl+F2`** (macOS) to focus menu bar
2. Navigate with arrow keys to find the action
3. Press **Enter** to execute

### Method 5: Find Action (Search) - ⚠️ May have issues

**Note:** Some Android Studio versions have a bug with Search Everywhere. If you get an error, use Method 1 or 2 instead.

1. **Press `Ctrl+Shift+A`** (Windows/Linux) or **`Cmd+Shift+A`** (macOS)

2. **Type:** "Capture Compose Preview"

3. **Press Enter** to execute

**If you get an IndexOutOfBoundsException:** This is a known IDE bug. Use right-click (Method 1) or keyboard shortcut (Method 2) instead.

## What Happens When You Use It

### Step-by-Step Process:

1. **Plugin finds previews:**
   - Scans the Kotlin file for `@Preview` annotations
   - Identifies all `@Composable` functions with previews

2. **Image capture:**
   - Tries multiple strategies:
     - Uses Android Studio's internal preview APIs (via reflection)
     - Captures screenshot from visible preview panel
     - Falls back to enhanced placeholder with metadata

3. **Saves images:**
   - Location: `/tmp/compose-previews/`
   - Filename format: `{FunctionName}_{index}.png`

4. **Sends to AI:**
   - Converts images to base64
   - Sends to AI agent for processing (if configured)

5. **Shows notification:**
   - Success: "Captured X preview(s) from {filename}"
   - Error: Shows error message if something fails

## Example Usage

### Testing with Jetchat Profile.kt

```bash
# 1. Launch sandbox IDE
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde

# 2. In Android Studio:
#    - File → Open → /Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat
#    - Navigate to: app/src/main/java/com/example/compose/jetchat/profile/Profile.kt
#    - Right-click → "Capture Compose Preview for AI"

# 3. Check results
ls -lh /tmp/compose-previews/
```

**Expected output:**
- `ConvPreviewLandscapeMeDefault_0.png`
- `ConvPreviewPortraitMeDefault_1.png`
- `ConvPreviewPortraitOtherDefault_2.png`
- `ProfileFabPreview_3.png`

## Requirements

- ✅ **Kotlin file** (`.kt` extension)
- ✅ **@Preview annotation** on composable functions
- ✅ **@Composable** annotation on preview functions
- ✅ **Android Studio** (not IntelliJ IDEA) for best results

## Accessibility & Keyboard-Only Usage

If you can't use right-click or mouse, here are **keyboard-only methods**:

### Option 1: Direct Keyboard Shortcut (Fastest)
- **Press `Ctrl+Alt+P`** (Windows/Linux) or **`Ctrl+Alt+P`** (macOS)
- Works immediately, no navigation needed
- **Recommended for keyboard-only users**

### Option 2: Menu Navigation (Keyboard)
1. **Focus menu bar:**
   - Windows/Linux: Press **`Alt`**
   - macOS: Press **`Ctrl+F2`**
2. **Navigate to Tools:**
   - Press **`T`** (or use arrow keys)
3. **Find action:**
   - Use arrow keys to navigate to "Capture Compose Preview for AI"
4. **Execute:**
   - Press **Enter**

### Option 3: Custom Keyboard Shortcut
If `Ctrl+Alt+P` doesn't work or conflicts:
1. **Settings/Preferences → Keymap**
2. Search for: "Capture Compose Preview"
3. Double-click the action
4. Press your preferred key combination
5. Click **OK**

### Option 4: Programmatic Access (For Scripts/Extensions)
You can also trigger it programmatically:
```kotlin
val action = ActionManager.getInstance().getAction("com.github.firebender.androidstudiocopilot.CapturePreviewAction")
action?.actionPerformed(AnActionEvent.createFromDataContext(...))
```

## Troubleshooting

### Action Not Appearing

**Problem:** "Capture Compose Preview for AI" doesn't show in context menu

**Solutions:**
1. Make sure you're right-clicking in a **Kotlin file** (`.kt`)
2. Check that the plugin is enabled:
   - **Settings/Preferences → Plugins**
   - Find "Compose Preview Capture"
   - Make sure it's checked/enabled
3. Restart Android Studio
4. Rebuild the plugin:
   ```bash
   ./gradlew clean buildPlugin
   ```

### No Previews Found

**Problem:** "No @Preview annotated composable functions found"

**Solutions:**
1. Verify the file has `@Preview` annotations
2. Make sure functions are `@Composable`
3. Check that the file is a Kotlin file (`.kt`)

### Images Not Captured

**Problem:** Action runs but no images are created

**Solutions:**
1. Check logs: **Help → Show Log in Finder/Explorer**
2. Look for errors in `idea.log`
3. Verify Android Studio version matches (2025.1.3.7)
4. Try opening preview panel manually first

### Keyboard Shortcut Not Working

**Problem:** `Ctrl+Alt+P` doesn't trigger the action

**Solutions:**
1. Check for conflicts:
   - **Settings/Preferences → Keymap**
   - Search for "Capture Compose Preview"
   - Verify shortcut is assigned
2. Change shortcut if needed:
   - Right-click on action → "Add Keyboard Shortcut"
   - Choose a different key combination

### Search Everywhere Error (IndexOutOfBoundsException)

**Problem:** Getting `IndexOutOfBoundsException` when using Find Action (`Ctrl+Shift+A`)

**Cause:** This is a known IntelliJ Platform bug, not related to the plugin.

**Solutions:**
1. **Use keyboard shortcut** (Method 2) - `Ctrl+Alt+P` - **Best option**
2. **Use Tools menu** (Method 3) - Navigate with keyboard (Alt+T)
3. **Use right-click** (Method 1) - If mouse is available
4. **Restart Android Studio** - Sometimes fixes Search Everywhere issues

### Can't Right-Click or Use Mouse

**Problem:** No mouse, trackpad issues, or remote desktop limitations

**Solutions:**
1. **Use keyboard shortcut** - `Ctrl+Alt+P` (Method 2) - **Recommended**
2. **Navigate Tools menu with keyboard:**
   - Press `Alt` (Windows/Linux) or `Ctrl+F2` (macOS)
   - Press `T` for Tools menu
   - Use arrow keys to find action
   - Press Enter
3. **Set a custom keyboard shortcut** - See "Customizing the Keyboard Shortcut" section
4. **Use menu bar navigation** - Focus menu bar and navigate with arrow keys

## Customizing the Keyboard Shortcut

1. **Settings/Preferences → Keymap**

2. **Search for:** "Capture Compose Preview"

3. **Right-click** → **"Add Keyboard Shortcut"**

4. **Press your desired key combination**

5. **Click OK**

## Checking Results

### View Captured Images

```bash
# List all captured previews
ls -lh /tmp/compose-previews/

# Open images (macOS)
open /tmp/compose-previews/

# View specific image
open /tmp/compose-previews/ProfileFabPreview_0.png
```

### Check Plugin Logs

1. **Help → Show Log in Finder/Explorer**
2. Open `idea.log`
3. Search for: "ComposePreview" or "CapturePreview"
4. Look for success/error messages

## Advanced Usage

### Programmatic Access

You can also access the service programmatically:

```kotlin
val service = project.service<ComposePreviewService>()
val previews = service.findPreviewFunctions(psiFile)
val image = service.capturePreview(previewFunction)
```

### Integration with Other Tools

The plugin saves images to `/tmp/compose-previews/`, so you can:
- Process images with scripts
- Upload to cloud storage
- Use in CI/CD pipelines
- Send to other services

## Next Steps

1. **Test with Jetchat** - See `TESTING_WITH_JETCHAT.md`
2. **Configure AI Integration** - Update `sendPreviewsToAI()` in `ComposePreviewService.kt`
3. **Improve Capture Quality** - Check logs and implement better rendering strategies

