# Keyboard-Only Guide: Compose Preview Capture

**Quick Reference for users who can't use right-click or mouse**

## Fastest Method: Keyboard Shortcut

1. Open a Kotlin file with `@Preview` functions
2. Press **`Ctrl+Option+P`** (macOS) or **`Ctrl+Alt+P`** (Windows/Linux)
3. Done! 

**That's it!** No mouse, no right-click, no navigation needed.

**Note for macOS:** The "Alt" key is actually the **Option key (⌥)** on your keyboard. It's usually located next to the spacebar, labeled as "option" or "⌥".

**Can't find Option key?** Use the menu navigation method below, or set a custom shortcut (see "Set a Custom Shortcut" section).

---

## Alternative: Menu Navigation

If the keyboard shortcut doesn't work or conflicts:

### macOS (Your System):
1. Press **`Ctrl+F2`** (focuses menu bar)
   - Or press **`Fn+Ctrl+F2`** if F2 is a function key
2. Press **`T`** (opens Tools menu)
3. Use **arrow keys** to find "Capture Compose Preview for AI"
4. Press **Enter**

**Alternative macOS method:**
- Press **`Ctrl+F2`** → Type **`T`** → Use arrow keys → Press **Enter**

### Windows/Linux:
1. Press **`Alt`** (focuses menu bar)
2. Press **`T`** (opens Tools menu)
3. Use **arrow keys** to find "Capture Compose Preview for AI"
4. Press **Enter**

---

## Set a Custom Shortcut (Easier Option)

If you can't find the Option key or `Ctrl+Option+P` doesn't work, set an easier shortcut:

1. **Open Settings:**
   - Press **`Cmd+,`** (Command + Comma)
   - Or: **`Ctrl+F2`** → Type **`S`** → Press Enter

2. **Go to Keymap:**
   - In Settings, click **"Keymap"** in the left sidebar
   - Or press **`Cmd+K`** to search, then type "keymap"

3. **Search for action:**
   - In the search box, type: **"Capture Compose Preview"**

4. **Set shortcut:**
   - **Right-click** (or **Ctrl+Click**) on "Capture Compose Preview for AI"
   - Select **"Add Keyboard Shortcut"**
   - Press a simple key combination like:
     - **`F9`** (function key - easy to remember)
     - **`Cmd+Shift+C`** (Command + Shift + C)
     - **`Ctrl+Shift+P`** (Control + Shift + P)
   - Click **OK**

5. **Done!** Now you can use your custom shortcut.

---

## Quick Troubleshooting

**Shortcut not working?**
- Check for conflicts in **Settings → Keymap**
- Try a different key combination
- Use menu navigation instead

**Action not in Tools menu?**
- Make sure plugin is enabled: **Settings → Plugins**
- Restart Android Studio
- Rebuild plugin: `./gradlew buildPlugin`

**Need help?**
- See full guide: `HOW_TO_USE.md`
- Check logs: **Help → Show Log in Finder/Explorer**

---

## Summary

**Best for keyboard-only users (macOS):**
- ✅ **`Ctrl+Option+P`** - Direct shortcut (fastest)
  - The Option key (⌥) is next to the spacebar
- ✅ **`Ctrl+F2` → `T` → Arrow keys → Enter** - Menu navigation (reliable)

**For Windows/Linux:**
- ✅ **`Ctrl+Alt+P`** - Direct shortcut
- ✅ **Alt → T → Arrow keys → Enter** - Menu navigation

**Avoid:**
- ❌ Right-click (requires mouse)
- ❌ `Ctrl+Shift+A` (Search Everywhere has bugs)

