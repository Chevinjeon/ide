# Compose Preview Capture

A plugin for Android Studio that captures Jetpack Compose preview images and sends them to AI agents for analysis.

<!-- Plugin description -->
# Compose Preview Capture

**Compose Preview Capture** is a plugin for Android Studio that allows you to extract images from `@Preview` annotated Compose functions and send them to AI agents for processing and analysis.

## Features

- 🔍 **Automatic Preview Discovery** - Finds all `@Preview` functions in your Kotlin files
- 📸 **Multi-Strategy Capture** - Uses Android Studio APIs, screenshots, or enhanced placeholders
- 🤖 **AI Integration** - Sends captured previews to AI agents for analysis
- 📊 **Parameter Extraction** - Captures preview metadata (dimensions, device, etc.)
- 💾 **Image Export** - Saves preview images for reference

## ⚠️ Important Note

**Actual preview rendering requires Android Studio APIs.** The plugin uses multiple strategies:
1. **Android Studio Preview APIs** (via reflection) - Requires Android Studio, not IntelliJ IDEA
2. **Screenshot Capture** - Falls back to capturing visible preview panels
3. **Enhanced Placeholder** - Final fallback with preview metadata

For best results, use **Android Studio** (not IntelliJ IDEA) and ensure Android plugins are enabled.

## Getting Started

1. **Right-click** in a Kotlin file with `@Preview` functions
2. Select **"Capture Compose Preview for AI"** from the context menu
3. The plugin will:
   - Find all preview functions
   - Capture them as images
   - Save to `/tmp/compose-previews/`
   - Send to AI agent for analysis

## Example

```kotlin
@Preview(widthDp = 400, heightDp = 800)
@Composable
fun MyPreview() {
    Text("Hello World")
}
```

Right-click → "Capture Compose Preview for AI" → Get AI analysis of your UI!

## Requirements

- Android Studio (not IntelliJ IDEA)
- Kotlin files with `@Preview` annotated composable functions
- Compose project

## Installation

### Development Build

```bash
./gradlew buildPlugin
```

Then install from `build/distributions/ComposePreviewCapture-*.zip`:
- <kbd>Settings/Preferences</kbd> > <kbd>Plugins</kbd> > <kbd>⚙️</kbd> > <kbd>Install plugin from disk...</kbd>

### Run in Sandbox (Development)

```bash
./gradlew runIde
```

This launches Android Studio with the plugin installed for testing.

## Development

See [HOW_TO_RUN.md](HOW_TO_RUN.md) for development setup and testing instructions.

## Documentation

- [Android Plugin Integration](ANDROID_PLUGIN_INTEGRATION.md) - **How to use IntelliJ's Android
  plugin APIs**
- [Architecture Diagrams](ARCHITECTURE_DIAGRAMS.md) - Visual architecture documentation
- [Quick Start Guide](QUICK_START_REAL_PREVIEWS.md) - Implementation guide
- [Implementation Status](IMPLEMENTATION_STATUS.md) - Current status and next steps
<!-- Plugin description end -->

---
Plugin based on the [IntelliJ Platform Plugin Template][template].

[template]: https://github.com/JetBrains/intellij-platform-plugin-template
[docs:plugin-description]: https://plugins.jetbrains.com/docs/intellij/plugin-user-experience.html#plugin-description-and-presentation
