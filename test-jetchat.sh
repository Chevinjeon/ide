#!/bin/bash

# Script to open Jetchat project and Profile.kt file in Android Studio
# Note: The right-click action must be done manually in the IDE

set -e

JETCHAT_PROJECT="/Users/chevinjeon/Downloads/firebender/compose-samples/compose-samples/Jetchat"
PROFILE_FILE="$JETCHAT_PROJECT/app/src/main/java/com/example/compose/jetchat/profile/Profile.kt"

echo "🚀 Opening Jetchat project in Android Studio..."
echo "📁 Project: $JETCHAT_PROJECT"
echo "📄 File: $PROFILE_FILE"
echo ""

# Check if we're in sandbox mode (runIde) or main Android Studio
if [ -n "$INTELLIJ_PLATFORM_SANDBOX" ] || pgrep -f "idea-sandbox" > /dev/null; then
    echo "✅ Running in sandbox IDE mode"
    echo ""
    echo "📋 Next steps (manual):"
    echo "   1. Wait for Android Studio to open"
    echo "   2. If project doesn't auto-open, go to: File → Open → $JETCHAT_PROJECT"
    echo "   3. Navigate to: app/src/main/java/com/example/compose/jetchat/profile/Profile.kt"
    echo "   4. Right-click in the file → 'Capture Compose Preview for AI'"
    echo ""
    echo "💡 Tip: You can use Cmd+Shift+O (macOS) or Ctrl+Shift+N (Linux/Windows) to quickly open Profile.kt"
else
    # Try to find Android Studio executable
    if [ -d "/Applications/Android Studio.app" ]; then
        STUDIO_APP="/Applications/Android Studio.app"
        STUDIO_EXEC="$STUDIO_APP/Contents/MacOS/studio"
        
        if [ -f "$STUDIO_EXEC" ]; then
            echo "🔧 Opening with Android Studio..."
            # Open project and file
            open -a "$STUDIO_APP" "$PROFILE_FILE"
            echo "✅ Android Studio should open with Profile.kt"
        else
            echo "⚠️  Android Studio executable not found at $STUDIO_EXEC"
            echo "   Trying alternative method..."
            open -a "Android Studio" "$PROFILE_FILE" 2>/dev/null || {
                echo "❌ Could not open Android Studio automatically"
                echo "   Please open manually:"
                echo "   1. Open Android Studio"
                echo "   2. File → Open → $JETCHAT_PROJECT"
                echo "   3. Navigate to Profile.kt"
            }
        fi
    else
        echo "⚠️  Android Studio not found in standard location"
        echo "   Please open manually:"
        echo "   1. Open Android Studio"
        echo "   2. File → Open → $JETCHAT_PROJECT"
        echo "   3. Navigate to Profile.kt"
    fi
    
    echo ""
    echo "📋 After opening, right-click in Profile.kt → 'Capture Compose Preview for AI'"
fi

echo ""
echo "🔍 To check results after capture:"
echo "   ls -lh /tmp/compose-previews/"
echo ""

