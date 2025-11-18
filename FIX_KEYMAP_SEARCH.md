# Fix: Action Not Showing in Keymap Search

If you search for "capture compose" in Keymap and see "Nothing to show", the plugin might not be loaded. Here's how to fix it:

## Step 1: Verify Plugin is Installed

1. **Settings → Plugins**
2. Search for: **"Compose Preview Capture"**
3. Check:
   - ✅ Is it in the "Installed" tab?
   - ✅ Is the checkbox checked (enabled)?

**If not installed:**
- You're in sandbox IDE - restart it:
  ```bash
  # Stop current IDE, then:
  cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
  ./gradlew runIde
  ```

## Step 2: Try Different Search Terms

In Keymap settings, try searching for:
- **"Capture"** (broader search)
- **"Preview"**
- **"Compose Preview"**
- **"AI"**

Sometimes the exact phrase doesn't match.

## Step 3: Check Right-Click Menu First

The action might work even if it doesn't show in Keymap:

1. **Open a Kotlin file** (like `Profile.kt`)
2. **Right-click** anywhere in the file
3. Look for **"Capture Compose Preview for AI"**

**If you see it here:** Plugin works! The Keymap search might just be buggy.

## Step 4: Restart IDE

Sometimes actions don't appear in Keymap until IDE is restarted:

1. **Close Android Studio completely**
2. **Restart:**
   ```bash
   ./gradlew runIde
   ```
3. **Try Keymap search again**

## Step 5: Add Shortcut Manually (If Action Works)

If right-click works but Keymap doesn't show it:

1. **Right-click in a Kotlin file**
2. **Right-click on "Capture Compose Preview for AI"** in the menu
3. Select **"Add Keyboard Shortcut"**
4. Press your preferred keys (like `F9`)
5. Click **OK**

## Step 6: Check Plugin Logs

1. **Help → Show Log in Finder/Explorer**
2. Open `idea.log`
3. Search for: **"Compose Preview Capture"** or **"CapturePreviewAction"**
4. Look for:
   - ✅ "Plugin loaded" messages
   - ❌ Error messages

## Quick Test: Does Right-Click Work?

**The fastest way to test if plugin works:**

1. Open `Profile.kt`
2. Right-click in the file
3. Do you see "Capture Compose Preview for AI"?

**If YES:** Plugin works! You can:
- Use right-click method
- Or add shortcut via right-click menu

**If NO:** Plugin not loaded - restart sandbox IDE

## Alternative: Use Tools Menu

Even if Keymap doesn't show it:

1. Click **"Tools"** in menu bar
2. Look for **"Capture Compose Preview for AI"**
3. If it's there, you can right-click it → "Add Keyboard Shortcut"

