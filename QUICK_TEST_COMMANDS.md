# Quick Test Commands for Jetchat Profile.kt

## Option 1: Using Sandbox IDE (Recommended)

```bash
# 1. Build plugin (if needed)
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew buildPlugin

# 2. Launch sandbox IDE with Jetchat project
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde &
sleep 10  # Wait for IDE to start

# 3. Open the project and file (when IDE is ready)
# In the sandbox IDE:
# - File → Open → /Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat
# - Press Cmd+Shift+O (macOS) or Ctrl+Shift+N (Linux/Windows)
# - Type: Profile.kt
# - Press Enter

# 4. Right-click in Profile.kt → "Capture Compose Preview for AI" (MANUAL)

# 5. Check results
ls -lh /tmp/compose-previews/
```

## Option 2: Using Script (Easier)

```bash
# Run the test script
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./test-jetchat.sh
```

Then manually:
1. Right-click in Profile.kt
2. Select "Capture Compose Preview for AI"

## Option 3: Direct File Open (If Android Studio is already running)

```bash
# Open Profile.kt directly (if Android Studio is running)
open -a "Android Studio" /Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat/app/src/main/java/com/example/compose/jetchat/profile/Profile.kt
```

Then manually:
1. Right-click in the file
2. Select "Capture Compose Preview for AI"

## One-Liner Commands

### For Sandbox Testing:
```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial && ./gradlew runIde
```
Then in IDE: Open project → Navigate to Profile.kt → Right-click → "Capture Compose Preview for AI"

### Check Results:
```bash
ls -lh /tmp/compose-previews/ && echo "✅ Preview images found!" || echo "❌ No previews captured yet"
```

## Note on Automation

The right-click action **cannot be automated** via command line because:
- IntelliJ Platform actions require the IDE's action system
- The action needs the PSI file context from the editor
- There's no CLI interface for triggering custom plugin actions

**Workaround:** You could add a keyboard shortcut:
1. **Settings/Preferences → Keymap**
2. Search for "Capture Compose Preview"
3. Assign a shortcut (e.g., `Cmd+Shift+P`)
4. Then you can trigger it with the keyboard shortcut instead of right-click

