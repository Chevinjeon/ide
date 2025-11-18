# Troubleshooting Guide

## Indexing Error: "It should not happen that project has seen file id in orphan queue"

This is an **IntelliJ Platform internal error**, not caused by the plugin. It occurs when the IDE's index files become corrupted or inconsistent.

### Quick Fixes (try in order)

#### 1. Invalidate Caches (Easiest)
**In Android Studio:**
- Go to **File → Invalidate Caches...**
- Check **"Clear file system cache and Local History"**
- Click **"Invalidate and Restart"**

This will rebuild all indexes and usually fixes the issue.

#### 2. Clean Sandbox (If using `./gradlew runIde`)
If you're testing the plugin in a sandbox IDE, clean the sandbox:

```bash
# Stop the sandbox IDE first, then:
rm -rf build/idea-sandbox

# Then run again:
./gradlew runIde
```

This creates a fresh sandbox with clean indexes.

#### 3. Clean Project Indexes (If using main Android Studio)
If you installed the plugin in your main Android Studio:

```bash
# Close Android Studio first, then:
cd /Users/chevinjeon/AndroidStudioProjects/MyApplication2
rm -rf .idea/index
rm -rf .idea/caches

# Then reopen Android Studio
```

#### 4. Rebuild Project
If the above don't work:

```bash
# In Android Studio:
Build → Rebuild Project
```

### Why This Happens

This error is a known IntelliJ Platform issue that can occur when:
- Index files get corrupted
- Projects are opened/closed frequently
- IDE crashes or is force-quit
- Multiple IDE instances access the same project
- Plugin development/testing causes index inconsistencies

### Prevention

- Always close Android Studio properly (don't force-quit)
- Avoid opening the same project in multiple IDE instances
- Clean sandbox regularly when developing plugins: `rm -rf build/idea-sandbox`

### Is This Related to the Plugin?

**No.** This is an IntelliJ Platform internal error. The plugin code doesn't interfere with indexing. However, if the error persists after cleaning caches, you can temporarily disable the plugin to verify:

1. **Settings/Preferences → Plugins**
2. Find "Compose Preview Capture"
3. Uncheck it
4. Restart IDE

If the error still occurs, it's definitely not plugin-related.

### Still Having Issues?

If none of the above work:
1. Check the full error log: **Help → Show Log in Finder/Explorer**
2. Look for patterns in `idea.log`
3. Try opening a different project to see if it's project-specific
4. Consider reporting to JetBrains: https://youtrack.jetbrains.com/

