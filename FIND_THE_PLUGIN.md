# Where to Find "Compose Preview Capture"

## ❌ NOT in Settings → Tools

The action **does not appear** in Settings → Tools. That's for configuring tools, not running actions.

## ✅ Where It Actually Appears

### Location 1: Tools Menu Bar (Top Menu)
1. Look at the **top menu bar** in Android Studio
2. Click **"Tools"** (between "Code" and "VCS")
3. Scroll down to find **"Capture Compose Preview for AI"**

### Location 2: Right-Click Context Menu
1. Open a **Kotlin file** (`.kt`) with `@Preview` functions
2. **Right-click anywhere** in the file
3. Look for **"Capture Compose Preview for AI"** in the context menu

### Location 3: Keyboard Shortcut
- Press **`Ctrl+Option+P`** (macOS) or **`Ctrl+Alt+P`** (Windows/Linux)
- Works when a Kotlin file is open

---

## First: Verify Plugin is Installed

### Step 1: Check if Plugin is Installed
1. Go to **Settings/Preferences → Plugins**
2. Search for: **"Compose Preview Capture"**
3. Check if it's:
   - ✅ **Installed** (shows in "Installed" tab)
   - ✅ **Enabled** (checkbox is checked)

### Step 2: If Not Installed
If you don't see it:

**Option A: Install from Build**
```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew buildPlugin
```

Then:
1. **Settings → Plugins → ⚙️ → Install plugin from disk...**
2. Select: `build/distributions/ComposePreviewCapture-*.zip`
3. Restart Android Studio

**Option B: Run in Sandbox (Easier)**
```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde
```
This launches Android Studio with the plugin already installed.

### Step 3: If Installed but Not Enabled
1. **Settings → Plugins**
2. Find "Compose Preview Capture"
3. **Check the checkbox** to enable it
4. **Restart Android Studio**

---

## Quick Test

1. **Open a Kotlin file** with `@Preview` functions
   - Example: `Profile.kt` in Jetchat project

2. **Right-click** in the file
   - You should see "Capture Compose Preview for AI"

3. **Or check Tools menu:**
   - Click **Tools** in the menu bar
   - Look for "Capture Compose Preview for AI"

4. **Or use keyboard:**
   - Press **`Ctrl+Option+P`** (macOS)

---

## Troubleshooting

### Action Still Not Appearing?

1. **Make sure you're in a Kotlin file** (`.kt` extension)
   - The action only appears for Kotlin files

2. **Check plugin is enabled:**
   - Settings → Plugins → Search "Compose Preview Capture"
   - Make sure checkbox is checked

3. **Restart Android Studio:**
   - Sometimes plugins need a restart to register actions

4. **Rebuild plugin:**
   ```bash
   cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
   ./gradlew clean buildPlugin
   ```

5. **Check logs:**
   - Help → Show Log in Finder/Explorer
   - Open `idea.log`
   - Search for "ComposePreview" or "CapturePreview"
   - Look for errors

### Still Can't Find It?

Try the keyboard shortcut directly:
- Open a Kotlin file
- Press **`Ctrl+Option+P`** (macOS)
- If it works, the plugin is installed but the menu item might be hidden

---

## Summary

**Where to look:**
- ✅ **Tools menu** (top menu bar) → "Capture Compose Preview for AI"
- ✅ **Right-click** in Kotlin file → "Capture Compose Preview for AI"
- ✅ **Keyboard:** `Ctrl+Option+P`

**NOT here:**
- ❌ Settings → Tools (that's for configuration, not actions)

