# Compose Preview Capture - Architecture Diagram

## System Overview

```
┌─────────────────────────────────────────────────────────────────┐
│                    Firebender Plugin                            │
│                                                                 │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │              User Interface Layer                        │  │
│  │                                                          │  │
│  │  • Right-click menu action                             │  │
│  │  • "Capture Compose Preview for AI"                    │  │
│  │  • Progress indicators                                  │  │
│  │  • Error dialogs                                        │  │
│  └───────────────┬──────────────────────────────────────────┘  │
│                  │                                              │
│                  ▼                                              │
│  ┌──────────────────────────��───────────────────────────────┐  │
│  │         ComposePreviewService                           │  │
│  │         (Project-Level Service)                          │  │
│  │                                                          │  │
│  │  • Lifecycle management                                 │  │
│  │  • Async coordination                                   │  │
│  │  • Image I/O                                            │  │
│  └───────────────┬──────────────────────────────────────────┘  │
│                  │                                              │
│                  ▼                                              │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │         ComposePreviewCapture                           │  │
│  │         (Core Logic)                                     │  │
│  │                                                          │  │
│  │  • PSI tree traversal                                   │  │
│  │  • Annotation parsing                                   │  │
│  │  • Image capture                                        │  │
│  │  • Base64 encoding                                      │  │
│  └─┬─────────────────────────────────────┬─────────────────┘  │
│    │                                     │                    │
│    │                                     │                    │
└────┼─────────────────────────────────────┼────────────────────┘
     │                                     │
     ▼                                     ▼
┌─────────────────┐              ┌─────────────────────┐
│  IntelliJ PSI   │              │ Android Studio      │
│  (Kotlin AST)   │              │ Preview System      │
│                 │              │                     │
│  • Find @Preview│              │  • Render previews  │
│  • Parse params │              │  • Component views  │
└─────────────────┘              └─────────────────────┘
```

## Data Flow

### 1. User Initiates Capture

```
User Action
    │
    ├─► Right-click in Kotlin file
    │
    ├─► Select "Capture Compose Preview for AI"
    │
    └─► CapturePreviewAction.actionPerformed()
            │
            ├─► Validate file is Kotlin
            │
            └─► Start async capture
```

### 2. Preview Discovery

```
ComposePreviewCapture.findPreviewsInFile()
    │
    ├─► PsiTreeUtil.findChildrenOfType(KtNamedFunction)
    │       │
    │       ├─► For each function:
    │       │   ├─► Check for @Preview annotation
    │       │   ├─► Check for @Composable annotation
    │       │   └─► Extract annotation parameters
    │       │
    │       └─► Build PreviewFunction objects
    │
    └─► Return List<PreviewFunction>
```

### 3. Image Capture (Current: Placeholder)

```
ComposePreviewCapture.capturePreviewImage()
    │
    ├─► Get preview parameters
    │   ├─► widthDp
    │   ├─► heightDp
    │   ├─► device
    │   └─► uiMode
    │
    ├─► [TODO] Render preview
    │   ├─► Option A: Use Android Studio APIs
    │   │   ├─► ComposePreviewManager
    │   │   ├─► Wait for render
    │   │   └─► Capture component
    │   │
    │   └─► Option B: Screenshot from panel
    │       ├─► Find preview panel
    │       ├─► Use PixelCopy
    │       └─► Extract bounds
    │
    └─► Return BufferedImage
```

### 4. AI Integration (Future)

```
PreviewImageData
    │
    ├─► Convert to base64
    │
    ├─► Build AI prompt
    │   ├─► "Analyze this Compose UI..."
    │   ├─► Add preview metadata
    │   └─► Include image(s)
    │
    └─► Send to Firebender AI
            │
            ├─► Chat service
            │
            └─► Agent tools
```

## Component Interaction

### Sequence Diagram: Capturing a Preview

```
User          Action          Service         Capture         PSI/Android
 │              │               │               │                  │
 │  Right-click │               │               │                  │
 │─────────────>│               │               │                  │
 │              │               │               │                  │
 │              │ Start capture │               │                  │
 │              │──────────────>│               │                  │
 │              │               │               │                  │
 │              │               │ Find previews │                  │
 │              │               │──────────────>│                  │
 │              │               │               │                  │
 │              │               │               │ Traverse PSI     │
 │              │               │               │─────────────────>│
 │              │               │               │                  │
 │              │               │               │  Functions       │
 │              │               │               │<─────────────────│
 │              │               │               │                  │
 │              │               │ Preview list  │                  │
 │              │               │<──────────────│                  │
 │              │               │               │                  │
 │              │               │ Capture each  │                  │
 │              │               │──────────────>│                  │
 │              │               │               │                  │
 │              │               │               │ Render preview   │
 │              │               │               │─────────────────>│
 │              │               │               │                  │
 │              │               │               │  Image           │
 │              │               │               │<─────────────────│
 │              │               │               │                  │
 │              │               │ Images        │                  │
 │              │               │<──────────────│                  │
 │              │               │               │                  │
 │              │   Save images │               │                  │
 │              │<──────────────│               │                  │
 │              │               │               │                  │
 │  Show result │               │               │                  │
 │<─────────────│               │               │                  │
 │              │               │               │                  │
```

## Data Structures

### PreviewFunction

```kotlin
┌────────────────────────────┐
│   PreviewFunction          │
├────────────────────────────┤
│ - name: String             │
│ - psiElement: PsiElement   │
│ - parameters: Preview...   │
└────────────────────────────┘
```

### PreviewParameters

```kotlin
┌────────────────────────────┐
│   PreviewParameters        │
├────────────────────────────┤
│ - name: String?            │
│ - widthDp: Int             │
│ - heightDp: Int            │
│ - showSystemUi: Boolean    │
│ - showBackground: Boolean  │
│ - fontScale: Float         │
│ - uiMode: Int              │
│ - device: String           │
│ - apiLevel: Int            │
└────────────────────────────┘
```

### PreviewImageData

```kotlin
┌────────────────────────────┐
│   PreviewImageData         │
├────────────────────────────┤
│ - functionName: String     │
│ - image: BufferedImage     │
│ - parameters: Preview...   │
└────────────────────────────┘
```

## Extension Points

### For AI Analysis

```
Preview Image
    │
    ├─► Accessibility Analysis
    │   ├─► Touch target sizes
    │   ├─► Color contrast
    │   └─► Screen reader hints
    │
    ├─► Design System Check
    │   ├─► Color palette
    │   ├─► Typography
    │   └─► Spacing
    │
    ├─► Layout Analysis
    │   ├─► Responsiveness
    │   ├─► Text overflow
    │   └─► Component alignment
    │
    └─► Best Practices
        ├─► State management
        ├─► Performance
        └─► Composition patterns
```

### For Testing Integration

```
Preview Capture
    │
    ├─► Screenshot Testing
    │   ├─► Generate reference images
    │   ├─► Compare with previous
    │   └─► Detect regressions
    │
    ├─► Visual Regression Testing
    │   ├─► Pixel-by-pixel diff
    │   ├─► Threshold comparison
    │   └─► Diff reports
    │
    └─► CI/CD Integration
        ├─► Automated captures
        ├─► PR comments with images
        └─► Approval workflows
```

## File Organization

```
src/main/kotlin/.../androidstudiocopilot/
│
├── ComposePreviewService.kt
│   └── Project-level service
│       ├── Lifecycle management
│       ├── Data structures
│       └── Utility methods
│
├── ComposePreviewCapture.kt
│   └── Core capture logic
│       ├── PSI traversal
│       ├── Annotation parsing
│       ├── Image rendering
│       └── Base64 encoding
│
└── actions/
    └── CapturePreviewAction.kt
        └── User interface
            ├── Action registration
            ├── Event handling
            └── User feedback
```

## Deployment Architecture

```
┌────────────────────────────────────────────────┐
│         IntelliJ Platform / Android Studio     │
│                                                │
│  ┌──────────────────────────────────────────┐ │
│  │     Firebender Plugin (JAR)              │ │
│  │                                          │ │
│  │  ┌────────────────────────────────────┐ │ │
│  │  │  Compose Preview Capture Module    │ │ │
│  │  │                                    │ │ │
│  │  │  • Service                         │ │ │
│  │  │  • Capture logic                   │ │ │
│  │  │  • Actions                         │ │ │
│  │  └────────────────────────────────────┘ │ │
│  │                                          │ │
│  │  Dependencies:                           │ │
│  │  • IntelliJ Platform SDK                │ │
│  │  • Kotlin PSI                           │ │
│  │  • Android Design Tools (optional)      │ │
│  └──────────────────────────────────────────┘ │
│                                                │
└────────────────────────────────────────────────┘
```

## Future Architecture

### With Full AI Integration

```
┌─────────────────────────────────────────────────────────┐
│                    Firebender Plugin                    │
│                                                         │
│  ┌─────────────────────────────────────────────────┐  │
│  │         Compose Preview System                  │  │
│  │                                                 │  │
│  │  ┌──────────────┐      ┌──────────────┐       │  │
│  │  │   Capture    │      │  Monitoring  │       │  │
│  │  │   Service    │◄────►│   Service    │       │  │
│  │  └──────┬───────┘      └──────────────┘       │  │
│  │         │                                      │  │
│  │         ▼                                      │  │
│  │  ┌──────────────┐      ┌──────────────┐       │  │
│  │  │  Image       │      │  Diff        │       │  │
│  │  │  Processing  │      │  Analysis    │       │  │
│  │  └──────┬───────┘      └──────────────┘       │  │
│  └─────────┼─────────────────────────────────────┘  │
│            │                                         │
│            ▼                                         │
│  ┌─────────────────────────────────────────────┐   │
│  │         AI Agent Integration                │   │
│  │                                             │   │
│  │  • Chat with images                         │   │
│  │  • Automated analysis                       │   │
│  │  • Feedback generation                      │   │
│  └─────────────────────────────────────────────┘   │
│                                                     │
└─────────────────────────────────────────────────────┘
```

## Performance Considerations

### Capture Pipeline

```
PSI Analysis    Image Capture    Processing    Storage/Upload
     │               │               │              │
     ├─ Fast         ├─ Slow         ├─ Medium      ├─ Slow
     │  (< 100ms)    │  (1-5s)       │  (< 500ms)   │  (varies)
     │               │               │              │
     └─► Cache       └─► Async       └─► Parallel   └─► Compress
         results         execution       processing      images
```

### Optimization Strategies

```
1. Lazy Loading
   └─► Only capture previews when requested

2. Caching
   └─► Cache rendered previews by content hash

3. Batch Processing
   └─► Group multiple previews together

4. Progressive Loading
   └─► Show low-res first, then high-res

5. Smart Scheduling
   └─► Capture during idle time
```

---

This architecture is designed to be:

- **Modular**: Easy to extend and modify
- **Scalable**: Handle large numbers of previews
- **Maintainable**: Clear separation of concerns
- **Performant**: Async operations and caching
- **Extensible**: Easy to add new features

The foundation is solid and ready for the next phase of implementation! 🚀
