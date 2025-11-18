# Quick Start: How to Use Compose Preview Capture

## ⚠️ Important: Android Studio Required

**Actual preview rendering requires Android Studio APIs** (not available in IntelliJ IDEA). The plugin uses multiple fallback strategies:
1. Android Studio Preview APIs (best quality)
2. Screenshot from visible preview panels
3. Enhanced placeholder with metadata

**Make sure you're using Android Studio, not IntelliJ IDEA.**

---

## Step 1: Install the Plugin

### Option A: Sandbox IDE (For Testing)
```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde
```

### Option B: Install in Your Main Android Studio
1. Build: `./gradlew buildPlugin`
2. Install: **Settings → Plugins → ⚙️ → Install plugin from disk...**
3. Select: `build/distributions/ComposePreviewCapture-*.zip`
4. Restart Android Studio

---

## Step 2: Open a Kotlin File with Previews

1. Open Android Studio
2. Open a project with Compose previews (e.g., Jetchat)
3. Navigate to a Kotlin file with `@Preview` functions
   - Example: `Profile.kt` in Jetchat project

---

## Step 3: Capture the Previews

### Method 1: Right-Click (Easiest)
1. **Right-click** anywhere in the Kotlin file
2. Select **"Capture Compose Preview for AI"**
3. Wait for the capture to complete

### Method 2: Keyboard Shortcut (Fastest)
1. Press **`Ctrl+Option+P`** (macOS) or **`Ctrl+Alt+P`** (Windows/Linux)
2. Done!

### Method 3: Tools Menu
1. **Tools → Capture Compose Preview for AI**

### Method 4: Menu Navigation (Keyboard Only)
1. Press **`Ctrl+F2`** (macOS) or **`Alt`** (Windows/Linux)
2. Press **`T`** (opens Tools menu)
3. Use arrow keys to find the action
4. Press **Enter**

---

## Step 4: Check Results

### View Captured Images
```bash
ls -lh /tmp/compose-previews/
```

You should see PNG files like:
- `ConvPreviewLandscapeMeDefault_0.png`
- `ConvPreviewPortraitMeDefault_1.png`
- etc.

### View Images (macOS)
```bash
open /tmp/compose-previews/
```

### Check Plugin Messages
After capturing, you'll see a notification showing:
- How many previews were captured
- Where images were saved
- If they were sent to AI agent

---

## Example: Testing with Jetchat

```bash
# 1. Launch sandbox IDE
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde

# 2. In Android Studio:
#    - File → Open → /Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat
#    - Open: app/src/main/java/com/example/compose/jetchat/profile/Profile.kt
#    - Right-click → "Capture Compose Preview for AI"

# 3. Check results
ls -lh /tmp/compose-previews/
```

---

## What the Plugin Does

1. **Finds all `@Preview` functions** in the file
2. **Captures images** for each preview using:
   - Android Studio's preview APIs (if available)
   - Screenshot from visible preview panel
   - Enhanced placeholder with metadata (fallback)
3. **Saves images** to `/tmp/compose-previews/`
4. **Sends to AI agent** (if configured)

---

## Requirements

- ✅ Kotlin file (`.kt` extension)
- ✅ Functions with `@Preview` annotation
- ✅ Functions must be `@Composable`
- ✅ Android Studio (not IntelliJ IDEA)

---

## Troubleshooting

**Action not appearing?**
- Make sure you're in a Kotlin file (`.kt`)
- Check plugin is enabled: **Settings → Plugins**
- Restart Android Studio

**No previews found?**
- Verify file has `@Preview` annotations
- Make sure functions are `@Composable`

**Images not captured?**
- Check logs: **Help → Show Log in Finder/Explorer**
- Look for errors in `idea.log`

**Can't find Option key (macOS)?**
- Use menu navigation: `Ctrl+F2` → `T` → Arrow keys → Enter
- Or set a custom shortcut: **Settings → Keymap**

---

## More Help

- **Full Guide:** See `HOW_TO_USE.md`
- **Keyboard Only:** See `KEYBOARD_ONLY_GUIDE.md`
- **Testing:** See `TESTING_WITH_JETCHAT.md`
- **Troubleshooting:** See `TROUBLESHOOTING.md`

