# How to Run the Compose Preview Capture Plugin

## Prerequisites

1. **Java 17+** - The project uses JVM toolchain 17
2. **Gradle** - The project includes Gradle wrapper (`./gradlew`)
3. **Android Studio or IntelliJ IDEA** - For testing the plugin

## Running the Plugin

### Option 1: Run in Sandbox IDE (Recommended for Development)

This will launch a sandbox Android Studio instance with your plugin installed:

```bash
cd /Users/chevinjeon/Downloads/firebender/android-studio-copilot-sourish-compose-trial
./gradlew runIde
```

**What this does:**
- Builds the plugin
- Launches Android Studio (AI 2025.1.3.7) in a sandbox environment
- Installs your plugin automatically
- Opens a test project

**First time setup:**
- The first run will download Android Studio and dependencies (may take a few minutes)
- Subsequent runs are much faster

### Option 2: Build Plugin JAR

To build the plugin JAR file for manual installation:

```bash
./gradlew buildPlugin
```

The JAR will be in: `build/distributions/Firebender-0.12.18.zip`

### Option 3: Run Tests

To run the test suite:

```bash
./gradlew test
```

Or run a specific test:

```bash
./gradlew test --tests "ComposePreviewCaptureTest"
```

## Testing the Compose Preview Capture Feature

### 1. Create a Test Kotlin File

Once the sandbox IDE launches:

1. Create a new Kotlin file (e.g., `TestPreviews.kt`)
2. Add a Compose preview function:

```kotlin
package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Phone", widthDp = 400, heightDp = 800)
@Composable
fun MyPreview() {
    Column {
        Text("Hello World")
        Text("This is a preview")
    }
}

@Preview(name = "Tablet", widthDp = 1000, heightDp = 800)
@Composable
fun TabletPreview() {
    Text("Tablet View")
}
```

### 2. Use the Capture Action

1. **Right-click** in the editor on the Kotlin file
2. Select **"Capture Compose Preview for AI"** from the context menu
3. The plugin will:
   - Find all `@Preview` functions
   - Capture them as images
   - Save images to temp directory
   - Send to AI agent (if integrated)

### 3. Check Results

- **Images saved to:** `/tmp/compose-previews/` (or your system temp directory)
- **Logs:** Check IDE logs for capture details:
  - `Help` > `Show Log in Finder` (macOS)
  - `Help` > `Show Log in Explorer` (Windows)
  - `Help` > `Show Log in File Manager` (Linux)

## Troubleshooting

### Plugin Not Appearing in Menu

1. **Check plugin is loaded:**
   - `Settings` > `Plugins` > Search for "Firebender"
   - Ensure it's enabled

2. **Verify file type:**
   - Action only appears for `.kt` (Kotlin) files
   - Make sure you're right-clicking in a Kotlin file

3. **Restart IDE:**
   - Sometimes plugins need a restart after installation

### Preview Not Found

1. **Check annotations:**
   - Function must have both `@Preview` and `@Composable` annotations
   - Import statements must be correct:
     ```kotlin
     import androidx.compose.ui.tooling.preview.Preview
     import androidx.compose.runtime.Composable
     ```

2. **Check file compilation:**
   - File must compile successfully
   - Preview rendering requires compiled code

### Capture Returns Placeholder

This is expected if:
- Android Studio preview APIs are not available
- Preview panel is not visible
- Project is not fully built

The plugin will still:
- Create enhanced placeholder with metadata
- Save images to temp directory
- Send to AI agent

### Build Errors

1. **Java version:**
   ```bash
   java -version  # Should show 17 or higher
   ```

2. **Gradle wrapper:**
   ```bash
   ./gradlew --version
   ```

3. **Clean build:**
   ```bash
   ./gradlew clean build
   ```

## Development Workflow

### Quick Iteration

1. Make code changes
2. Run `./gradlew runIde` (or use IDE's run configuration)
3. Test in sandbox IDE
4. Repeat

### Debugging

1. **Set breakpoints** in your code
2. **Run in debug mode:**
   - In IntelliJ IDEA: Right-click `runIde` task > Debug
   - Or: `./gradlew runIde --debug-jvm`

3. **Check logs:**
   - IDE logs show debug information
   - Look for messages from `ComposePreviewCapture` logger

## Configuration

### Change Target IDE Version

Edit `gradle.properties`:
```properties
platformType = AI  # or IC for IntelliJ IDEA
platformVersion = 2025.1.3.7
```

### Add Android Studio Plugins

Edit `gradle.properties`:
```properties
platformPlugins = org.jetbrains.android:253.20558.43,com.android.tools.design:253.20558.43
```

## Next Steps

1. **Test with real Android project:**
   - Open an existing Compose project
   - Try capturing real previews

2. **Integrate with Firebender chat:**
   - Find your chat service class
   - Update `sendToFirebenderChat()` in `ComposePreviewService.kt`

3. **Enhance rendering:**
   - Test reflection-based capture in real Android Studio
   - Improve component finding logic

## Useful Commands

```bash
# Run plugin in sandbox
./gradlew runIde

# Build plugin JAR
./gradlew buildPlugin

# Run tests
./gradlew test

# Clean build
./gradlew clean

# Check for updates
./gradlew dependencyUpdates

# View available tasks
./gradlew tasks
```

## IDE Run Configuration

You can also create a run configuration in IntelliJ IDEA:

1. **Run** > **Edit Configurations**
2. **Add** > **Gradle**
3. **Tasks:** `runIde`
4. **Gradle project:** Select your project
5. Click **OK** and run

This allows you to run/debug directly from the IDE!

