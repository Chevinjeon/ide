# How to Check Logs and Fix Placeholder Images

## Quick Check: What APIs Are Available?

The plugin runs `exploreAndroidStudioAPIs()` on startup. Check what it found:

1. **Help → Show Log in Finder/Explorer**
2. Open `idea.log`
3. Search for: `"Exploring Android Studio Compose Preview APIs"`
4. Look for lines like:
   ```
   ✅ Class found: com.android.tools.idea.compose.preview.ComposePreviewManager
   📝 Method: void init(Project)
   📝 Method: PreviewElement findPreviewElement(...)
   ```

## What You Should See

### ✅ Good Signs:
- `✅ Class found: com.android.tools.idea.compose.preview.ComposePreviewManager`
- `✅ Class found: com.android.tools.idea.compose.preview.ComposePreviewRepresentationProvider`
- Methods listed with signatures

### ❌ Problem Signs:
- `❌ Class not found: ...` for all classes
- No API exploration output at all
- Errors about missing classes

## Why Placeholder Images?

The code has placeholder methods that return `null`:

1. `createPreviewElement()` - Returns `null` (line 237)
2. `renderPreviewElement()` - Returns `null` (line 269)
3. `createPreviewElementFromPSI()` - Returns `null` (line 255)
4. `renderPreviewElementDirect()` - Returns `null` (line 282)

These need to be implemented based on what APIs are available in your Android Studio version.

## Next Steps

1. **Check the logs** - See what APIs are available
2. **Share the API exploration output** - I can help implement based on what's available
3. **Or implement yourself** - See `QUICK_START_REAL_PREVIEWS.md` for guide

## Quick Command to Check Logs

```bash
# Find the log file
# macOS: ~/Library/Logs/Google/AndroidStudio*/idea.log
# Or use: Help → Show Log in Finder

# Search for API exploration
grep -A 50 "Exploring Android Studio Compose Preview APIs" ~/Library/Logs/Google/AndroidStudio*/idea.log | head -100
```

## What to Share

If you want help implementing, share:
1. The API exploration output (lines starting with `✅ Class found:`)
2. Any error messages from capture attempts
3. Your Android Studio version

