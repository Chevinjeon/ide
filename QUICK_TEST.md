# Quick Test Guide - Duplicate Capture Fix

## ✅ Build Status
Plugin rebuilt successfully with duplicate capture fix!

## 🚀 Quick Test Steps

### Step 1: Launch Sandbox IDE
```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde
```

### Step 2: Open Test File
1. In the sandbox IDE, open:
   ```
   /Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat
   ```
2. Navigate to:
   ```
   app/src/main/java/com/example/compose/jetchat/profile/Profile.kt
   ```

### Step 3: Open Preview Panel
1. Click the **Split** or **Design** button in the editor
2. Wait for previews to render (you should see multiple preview thumbnails)

### Step 4: Test the Plugin
**Method 1: Right-Click**
- Right-click anywhere in `Profile.kt`
- Select **"Capture Compose Preview for AI"**

**Method 2: Tools Menu**
- Go to **Tools** → **Compose Preview Capture** → **Capture Compose Preview for AI**

**Method 3: Keyboard Shortcut**
- Press **`Ctrl+Alt+P`** (Mac: **`Cmd+Option+P`**)

### Step 5: Verify Results

#### ✅ What You Should See:
1. **Success Message:**
   ```
   Captured X preview(s) from Profile.kt
   Images saved to: /tmp/compose-previews
   Sent to AI agent for analysis
   ```
   - **X should equal the number of unique @Preview functions** (not duplicates!)

2. **Check Images:**
   ```bash
   # In terminal
   ls -lh /tmp/compose-previews/
   ```
   - You should see **one image per unique preview function**
   - File names like: `ProfilePreview_0.png`, `ProfilePreviewDark_1.png`, etc.
   - **No duplicate images!**

3. **Check Logs:**
   - **Help** → **Show Log in Finder/Explorer** → `idea.log`
   - Search for: `ComposePreviewCapture`
   - Look for:
     ```
     Found X previews in Profile.kt
     Captured X previews from visible preview panel
     ```
   - **X should match the number of unique previews**

## 🔍 What to Verify

### ✅ Success Indicators:
- [ ] Only **one image per unique preview function** (no duplicates)
- [ ] Success message shows correct count
- [ ] Logs show "Captured X previews from visible preview panel"
- [ ] Images are saved with unique names

### ⚠️ If You Still See Duplicates:
1. **Check the log file** for error messages
2. **Verify preview panel is open** (Split/Design view)
3. **Check if Android plugin is loaded:**
   - Settings → Plugins → Search for "Android Support"
   - Should be enabled

## 📊 Expected Results for Profile.kt

The `Profile.kt` file typically has multiple `@Preview` functions:
- `ProfilePreview` (light mode)
- `ProfilePreviewDark` (dark mode)
- Possibly more variations

**Expected:** One image per unique preview function
**Not Expected:** 4 identical images of the same preview

## 🐛 Troubleshooting

### Still Getting Duplicates?
1. **Clear old images:**
   ```bash
   rm -rf /tmp/compose-previews
   ```

2. **Restart sandbox IDE:**
   - Close the IDE
   - Run `./gradlew runIde` again

3. **Check logs for errors:**
   - Look for `AndroidPluginPreviewCapture` errors
   - Check if `captureAllVisiblePreviews()` is being called

### No Images Captured?
1. Make sure preview panel is **open** (Split/Design view)
2. Wait for previews to **finish rendering**
3. Check logs for error messages

## 🎯 Test Checklist

- [ ] Plugin builds successfully
- [ ] Sandbox IDE launches
- [ ] Preview panel opens and shows previews
- [ ] Plugin action works (right-click/Tools/shortcut)
- [ ] Success message appears
- [ ] **Only one image per unique preview** (no duplicates!)
- [ ] Images saved to `/tmp/compose-previews/`
- [ ] Logs show correct preview count

## 📝 Next Steps

After verifying the fix works:
1. Test with different files (more/fewer previews)
2. Test with preview panel closed (should create placeholders)
3. Test with files that have duplicate preview names
4. Verify AI integration receives correct number of images

