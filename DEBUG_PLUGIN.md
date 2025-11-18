# Debug: Plugin Not Appearing

## Step 1: Verify Plugin is Installed

1. **Settings → Plugins**
2. Search for: **"Compose Preview Capture"**
3. Check:
   - ✅ Is it listed in "Installed" tab?
   - ✅ Is the checkbox checked (enabled)?

**If not installed:**
- You're running in sandbox IDE - it should auto-install
- If not, install from: `build/distributions/ComposePreviewCapture-*.zip`

## Step 2: Check Plugin is Loaded

1. **Help → Show Log in Finder/Explorer**
2. Open `idea.log`
3. Search for: **"Compose Preview Capture"** or **"CapturePreviewAction"**
4. Look for:
   - ✅ "Plugin 'Compose Preview Capture' loaded"
   - ❌ Any errors about the plugin

## Step 3: Test Right-Click First

The right-click menu is more reliable:

1. **Open `Profile.kt`** (or any Kotlin file)
2. **Right-click** anywhere in the file
3. Look for **"Capture Compose Preview for AI"**

**If you see it here:** The plugin works, just Tools menu issue
**If you don't see it:** Plugin might not be loaded

## Step 4: Test Keyboard Shortcut

1. **Open `Profile.kt`**
2. Press **`Ctrl+Option+P`** (macOS)
3. Does it trigger the action?

**If yes:** Plugin works, just menu visibility issue
**If no:** Plugin not loaded or shortcut conflict

## Step 5: Force Plugin Reload

If plugin isn't loading:

1. **Stop the sandbox IDE** (close it completely)
2. **Clean build:**
   ```bash
   cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
   ./gradlew clean
   rm -rf build/idea-sandbox
   ```
3. **Rebuild and restart:**
   ```bash
   ./gradlew buildPlugin
   ./gradlew runIde
   ```

## Step 6: Check for Errors

1. **Help → Show Log in Finder/Explorer**
2. Open `idea.log`
3. Search for: **"ERROR"** or **"Exception"**
4. Look for errors related to:
   - `CapturePreviewAction`
   - `ComposePreviewCapture`
   - Plugin loading

## Step 7: Verify Action Registration

The action should be registered in:
- `src/main/resources/META-INF/plugin.xml`
- Look for `<action id="com.github.firebender.androidstudiocopilot.CapturePreviewAction">`

## Quick Test Commands

```bash
# Check if plugin ZIP exists
ls -lh build/distributions/ComposePreviewCapture-*.zip

# Clean and rebuild
./gradlew clean buildPlugin

# Check plugin.xml is correct
grep -A 10 "CapturePreviewAction" src/main/resources/META-INF/plugin.xml
```

## Common Issues

### Issue 1: Plugin Not Enabled
**Solution:** Settings → Plugins → Enable "Compose Preview Capture"

### Issue 2: Sandbox IDE Not Using Latest Build
**Solution:** Stop IDE, run `./gradlew clean runIde`

### Issue 3: Action Hidden by update() Method
**Solution:** Already fixed - action should always be visible now

### Issue 4: Tools Menu Group Not Working
**Solution:** Use right-click menu instead (more reliable)

## Alternative: Use Right-Click

The right-click menu is the most reliable way:

1. Open any Kotlin file
2. Right-click
3. Look for "Capture Compose Preview for AI"

This should work even if Tools menu doesn't show it.

