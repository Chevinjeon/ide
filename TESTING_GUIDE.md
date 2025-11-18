# Testing Guide for Compose Preview Capture Plugin

## ✅ Build Status
Plugin successfully built: `ComposePreviewCapture-0.12.18.zip` (28MB)

## 🚀 Quick Start Testing

### Step 1: Run the Plugin in Sandbox IDE

```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde
```

This will:
- Launch Android Studio (sandbox) with your plugin installed
- Load the Android plugins needed for Compose preview rendering
- Open a new IDE instance for testing

**Note:** The first run may take a few minutes. Subsequent runs will be faster.

### Step 2: Open a Compose Project

1. **Option A: Use Jetchat (Recommended)**
   ```bash
   # In the sandbox IDE, open:
   /Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat
   ```

2. **Option B: Use Your Own Project**
   - Open any Android project with Compose previews
   - Navigate to a Kotlin file with `@Preview` functions

### Step 3: Test the Plugin

#### Method 1: Right-Click Menu
1. Open a Kotlin file with `@Preview` functions (e.g., `Profile.kt` in Jetchat)
2. Right-click anywhere in the file
3. Select **"Capture Compose Preview for AI"**

#### Method 2: Tools Menu
1. Open a Kotlin file with `@Preview` functions
2. Go to **Tools** → **Compose Preview Capture** → **Capture Compose Preview for AI**

#### Method 3: Keyboard Shortcut
1. Open a Kotlin file with `@Preview` functions
2. Press **`Ctrl+Alt+P`** (or **`Cmd+Option+P`** on Mac)

### Step 4: Verify Results

After running the action, you should see:

1. **Success Message:**
   ```
   Captured X preview(s) from [filename]
   Images saved to: /tmp/compose-previews
   Sent to AI agent for analysis
   ```

2. **Check Logs:**
   - **Help** → **Show Log in Finder/Explorer**
   - Open `idea.log`
   - Search for: `ComposePreviewCapture` or `AndroidPluginPreviewCapture`
   - Look for messages like:
     ```
     ✓ Successfully captured preview via Android plugin: [preview name]
     ```

3. **Check Saved Images:**
   ```bash
   # In terminal
   ls -lh /tmp/compose-previews/
   ```
   You should see PNG files like: `PreviewFunctionName_0.png`

## 🔍 What to Look For

### ✅ Success Indicators:
- Action appears in Tools menu (may be grayed out if no Kotlin file is open)
- Action is enabled when a Kotlin file is open
- Success message appears after running
- Images are saved to `/tmp/compose-previews/`
- Log shows: `✓ Successfully captured preview via Android plugin`

### ⚠️ Expected Behavior:
- **If preview panel is NOT open:** May fall back to placeholder images
- **If preview panel IS open:** Should capture actual rendered previews
- **If Android plugin not loaded:** Will gracefully fall back to placeholders

## 🐛 Troubleshooting

### Plugin Not Appearing in Tools Menu

1. **Check if plugin is enabled:**
   - **Settings** → **Plugins** → Search for "Compose Preview Capture"
   - Make sure it's checked/enabled

2. **Restart the sandbox IDE:**
   ```bash
   # Close the sandbox IDE, then:
   ./gradlew runIde
   ```

3. **Check for errors in logs:**
   - **Help** → **Show Log in Finder/Explorer** → `idea.log`
   - Look for errors related to `plugin.xml` or action registration

### Action is Grayed Out

- Make sure a **Kotlin file** (`.kt`) is open
- The file should contain `@Preview` annotated functions
- Try opening the file in the editor (not just selecting it in the project tree)

### No Images Captured

1. **Check if previews exist:**
   - Look for `@Preview` annotations in the file
   - Make sure functions are annotated with both `@Preview` and `@Composable`

2. **Try opening the preview panel:**
   - Click the **Split** or **Design** button in the editor
   - This ensures the preview is rendered
   - Then try capturing again

3. **Check logs for errors:**
   - Look for `AndroidPluginPreviewCapture` messages
   - Check for `ClassNotFoundException` or `NoClassDefFoundError`

### Preview Rendering Not Working

This is expected if:
- Running in IntelliJ IDEA (not Android Studio)
- Android plugin is not loaded
- Preview panel is not open

The plugin will fall back to **enhanced placeholder images** with preview metadata.

## 📝 Testing Checklist

- [ ] Plugin builds successfully
- [ ] Sandbox IDE launches
- [ ] Plugin appears in Tools menu
- [ ] Action is enabled for Kotlin files
- [ ] Action works via right-click
- [ ] Action works via keyboard shortcut
- [ ] Success message appears
- [ ] Images are saved to `/tmp/compose-previews/`
- [ ] Logs show successful capture (if preview panel is open)
- [ ] Placeholder images are generated (if preview not rendered)

## 🎯 Next Steps

1. **Test with different preview configurations:**
   - Different `@Preview` parameters (widthDp, heightDp, etc.)
   - Multiple previews in one file
   - Preview groups

2. **Test AI integration:**
   - Check if images are sent to the AI agent
   - Verify base64 encoding works correctly

3. **Test edge cases:**
   - Files with no previews
   - Files with syntax errors
   - Large preview images

## 📚 Additional Resources

- **Quick Start:** See `QUICK_START.md`
- **How to Use:** See `HOW_TO_USE.md`
- **Architecture:** See `ARCHITECTURE_DIAGRAMS.md`
- **Troubleshooting:** See `TROUBLESHOOTING.md`

