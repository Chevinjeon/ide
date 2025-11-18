# Compose Preview Capture Plugin - Architecture Diagrams

This document contains Mermaid diagrams visualizing the architecture and flow of the Compose Preview Capture plugin.

## Table of Contents
1. [Component Architecture](#component-architecture)
2. [Class Diagram](#class-diagram)
3. [Sequence Diagram - Capture Flow](#sequence-diagram---capture-flow)
4. [Capture Strategy Flow](#capture-strategy-flow)
5. [Data Flow Diagram](#data-flow-diagram)
6. [Integration Points](#integration-points)

---

## Component Architecture

```mermaid
graph TB
    subgraph "User Interface Layer"
        Action[CapturePreviewAction]
        Menu[Right-Click Menu]
    end
    
    subgraph "Service Layer"
        Service[ComposePreviewService<br/>Project-Level Service]
        Capture[ComposePreviewCapture<br/>Core Logic]
    end
    
    subgraph "Capture Strategies"
        Strategy1[Strategy 1: Preview API<br/>via Reflection]
        Strategy2[Strategy 2: Screenshot<br/>from Visible Panel]
        Strategy3[Strategy 3: Enhanced<br/>Placeholder]
    end
    
    subgraph "External Systems"
        PSI[IntelliJ PSI<br/>Kotlin AST]
        AndroidStudio[Android Studio<br/>Preview APIs]
        AIService[Firebender<br/>AI Agent]
        FileSystem[File System<br/>Temp Storage]
    end
    
    Menu --> Action
    Action --> Service
    Service --> Capture
    Capture --> Strategy1
    Capture --> Strategy2
    Capture --> Strategy3
    
    Strategy1 --> AndroidStudio
    Strategy2 --> AndroidStudio
    Strategy3 --> Capture
    
    Capture --> PSI
    Service --> AIService
    Service --> FileSystem
    
    style Action fill:#e1f5ff
    style Service fill:#fff4e1
    style Capture fill:#ffe1f5
    style Strategy1 fill:#e1ffe1
    style Strategy2 fill:#e1ffe1
    style Strategy3 fill:#e1ffe1
    style AIService fill:#ffe1e1
```

---

## Class Diagram

```mermaid
classDiagram
    class ComposePreviewService {
        -Project project
        -CoroutineScope cs
        -Logger log
        +findPreviewFunctions(psiFile: PsiFile) List~PreviewFunction~
        +capturePreview(previewFunction: PreviewFunction) BufferedImage?
        +savePreviewImage(image: BufferedImage, path: String) Boolean
        +captureAndProcessPreviews(psiFile: PsiFile, callback: Function) void
        +findPreviewAtCaret(editor: Editor, psiFile: PsiFile) PreviewFunction?
        +sendPreviewsToAI(previewData: List~PreviewImageData~, prompt: String) void
        -sendToFirebenderChat(prompt: String, imageData: List) void
    }
    
    class ComposePreviewCapture {
        -Project project
        -Logger log
        -Class composePreviewRepresentationClass
        -Class previewRepresentationProviderClass
        +findPreviewsInFile(psiFile: PsiFile) List~PreviewFunction~
        +capturePreviewImage(previewFunction: PreviewFunction) BufferedImage?
        +captureAllPreviews(psiFile: PsiFile) List~PreviewImageData~
        +captureComponent(component: JComponent) BufferedImage
        -tryCaptureViaPreviewAPI(previewFunction: PreviewFunction) BufferedImage?
        -tryCaptureFromVisiblePreview(previewFunction: PreviewFunction) BufferedImage?
        -createEnhancedPlaceholderImage(previewFunction: PreviewFunction) BufferedImage
        -getPreviewRepresentationProvider(virtualFile: VirtualFile) Any?
        -getPreviewRepresentation(provider: Any?, psiFile: PsiFile) Any?
        -getRenderedComponent(representation: Any?) JComponent?
        -findPreviewPanelInEditor(editor: Editor) JComponent?
        -findPreviewComponentRecursive(component: Component?) JComponent?
    }
    
    class CapturePreviewAction {
        -Logger log
        +actionPerformed(event: AnActionEvent) void
        +update(event: AnActionEvent) void
    }
    
    class PreviewFunction {
        +String name
        +PsiElement psiElement
        +PreviewParameters parameters
    }
    
    class PreviewParameters {
        +String? name
        +Int widthDp
        +Int heightDp
        +Boolean showSystemUi
        +Boolean showBackground
        +Float fontScale
        +Int uiMode
        +String device
    }
    
    class PreviewImageData {
        +String functionName
        +BufferedImage image
        +PreviewParameters parameters
    }
    
    ComposePreviewService --> ComposePreviewCapture : uses
    ComposePreviewService --> PreviewFunction : creates
    ComposePreviewService --> PreviewImageData : creates
    CapturePreviewAction --> ComposePreviewService : uses
    ComposePreviewCapture --> PreviewFunction : creates
    ComposePreviewCapture --> PreviewImageData : creates
    PreviewFunction --> PreviewParameters : contains
    PreviewImageData --> PreviewParameters : contains
```

---

## Sequence Diagram - Capture Flow

```mermaid
sequenceDiagram
    participant User
    participant Action as CapturePreviewAction
    participant Service as ComposePreviewService
    participant Capture as ComposePreviewCapture
    participant PSI as IntelliJ PSI
    participant Strategy1 as Preview API
    participant Strategy2 as Screenshot
    participant Strategy3 as Placeholder
    participant AI as AI Agent
    participant FS as File System
    
    User->>Action: Right-click → "Capture Preview"
    Action->>Action: Validate file is .kt
    Action->>Service: Get service instance
    Action->>Capture: Create capture instance
    Action->>Capture: captureAllPreviews(psiFile)
    
    Capture->>PSI: findPreviewsInFile(psiFile)
    PSI-->>Capture: List~PreviewFunction~
    
    loop For each preview
        Capture->>Capture: capturePreviewImage(preview)
        
        alt Strategy 1: Preview API
            Capture->>Strategy1: tryCaptureViaPreviewAPI()
            Strategy1->>Strategy1: Get ComposePreviewRepresentationProvider
            Strategy1->>Strategy1: Get PreviewRepresentation
            Strategy1->>Strategy1: Get rendered component
            Strategy1-->>Capture: BufferedImage?
        else Strategy 2: Screenshot
            Capture->>Strategy2: tryCaptureFromVisiblePreview()
            Strategy2->>Strategy2: Find preview panel in editor
            Strategy2->>Strategy2: Capture component
            Strategy2-->>Capture: BufferedImage?
        else Strategy 3: Placeholder
            Capture->>Strategy3: createEnhancedPlaceholderImage()
            Strategy3-->>Capture: BufferedImage
        end
        
        Capture-->>Capture: PreviewImageData
    end
    
    Capture-->>Action: List~PreviewImageData~
    
    Action->>Service: savePreviewImage() for each
    Service->>FS: Write PNG files
    FS-->>Service: Success
    
    Action->>Service: sendPreviewsToAI(previewData)
    Service->>Service: Convert images to base64
    Service->>Service: Build AI prompt
    Service->>AI: sendToFirebenderChat()
    AI-->>Service: Acknowledgment
    
    Action->>User: Show success message
```

---

## Capture Strategy Flow

```mermaid
flowchart TD
    Start([User Triggers Capture]) --> FindPreviews[Find @Preview Functions<br/>via PSI]
    FindPreviews --> LoopStart{For each<br/>Preview Function}
    
    LoopStart --> TryStrategy1[Strategy 1:<br/>Try Preview API]
    TryStrategy1 --> CheckAPI{Android Studio<br/>APIs Available?}
    
    CheckAPI -->|Yes| GetProvider[Get ComposePreview<br/>RepresentationProvider]
    GetProvider --> GetRepresentation[Get Preview<br/>Representation]
    GetRepresentation --> GetComponent[Get Rendered<br/>Component]
    GetComponent --> Capture1[Capture Component<br/>as Image]
    Capture1 --> Success1[✓ Success]
    
    CheckAPI -->|No| TryStrategy2[Strategy 2:<br/>Try Screenshot]
    GetComponent -->|Error| TryStrategy2
    
    TryStrategy2 --> FindPanel[Find Preview Panel<br/>in Editor]
    FindPanel --> CheckVisible{Preview<br/>Visible?}
    
    CheckVisible -->|Yes| Capture2[Capture Panel<br/>as Screenshot]
    Capture2 --> Success2[✓ Success]
    
    CheckVisible -->|No| TryStrategy3[Strategy 3:<br/>Enhanced Placeholder]
    TryStrategy2 -->|Error| TryStrategy3
    
    TryStrategy3 --> CreatePlaceholder[Create Placeholder<br/>with Metadata]
    CreatePlaceholder --> Success3[✓ Fallback Success]
    
    Success1 --> SaveImage[Save Image<br/>to Temp Directory]
    Success2 --> SaveImage
    Success3 --> SaveImage
    
    SaveImage --> SendToAI[Send to AI Agent]
    SendToAI --> NextPreview{More<br/>Previews?}
    
    NextPreview -->|Yes| LoopStart
    NextPreview -->|No| End([Complete])
    
    style TryStrategy1 fill:#e1ffe1
    style TryStrategy2 fill:#fff4e1
    style TryStrategy3 fill:#ffe1f5
    style Success1 fill:#90EE90
    style Success2 fill:#90EE90
    style Success3 fill:#FFB6C1
```

---

## Data Flow Diagram

```mermaid
flowchart LR
    subgraph Input
        KotlinFile[Kotlin File<br/>with @Preview]
    end
    
    subgraph Processing
        PSI[PSI Traversal]
        Extract[Extract Parameters]
        Render[Render Preview]
        Capture[Capture Image]
    end
    
    subgraph Output
        ImageData[PreviewImageData<br/>- functionName<br/>- BufferedImage<br/>- parameters]
        Base64[Base64 Encoded<br/>Image String]
        File[PNG File<br/>in /tmp]
        AIMessage[AI Message<br/>with Images]
    end
    
    KotlinFile --> PSI
    PSI --> Extract
    Extract --> Render
    Render --> Capture
    Capture --> ImageData
    
    ImageData --> Base64
    ImageData --> File
    ImageData --> AIMessage
    
    style KotlinFile fill:#e1f5ff
    style ImageData fill:#fff4e1
    style AIMessage fill:#ffe1e1
```

---

## Integration Points

```mermaid
graph TB
    subgraph "Plugin Core"
        Plugin[Firebender Plugin]
    end
    
    subgraph "IntelliJ Platform"
        PSI[PSI API<br/>Kotlin AST]
        Editor[Editor API<br/>File Management]
        Service[Service API<br/>Project Services]
    end
    
    subgraph "Android Studio"
        PreviewAPI[Compose Preview APIs<br/>ComposePreviewRepresentation]
        DesignTools[Design Tools<br/>Preview Rendering]
    end
    
    subgraph "Firebender"
        ChatService[Chat Service<br/>Message Handling]
        Agent[AI Agent<br/>Image Analysis]
    end
    
    subgraph "System"
        FileSystem[File System<br/>Image Storage]
        Swing[Swing Components<br/>UI Rendering]
    end
    
    Plugin --> PSI
    Plugin --> Editor
    Plugin --> Service
    Plugin --> PreviewAPI
    Plugin --> DesignTools
    Plugin --> ChatService
    Plugin --> Agent
    Plugin --> FileSystem
    Plugin --> Swing
    
    PreviewAPI -.->|Reflection| DesignTools
    ChatService --> Agent
    
    style Plugin fill:#e1f5ff
    style ChatService fill:#ffe1e1
    style Agent fill:#ffe1e1
    style PreviewAPI fill:#e1ffe1
```

---

## State Diagram - Preview Capture Lifecycle

```mermaid
stateDiagram-v2
    [*] --> Idle
    
    Idle --> Finding: User Triggers Action
    Finding --> Parsing: PSI Traversal
    Parsing --> Rendering: Preview Functions Found
    
    Rendering --> Strategy1: Attempt Strategy 1
    Strategy1 --> Success: API Available
    Strategy1 --> Strategy2: API Unavailable
    
    Strategy2 --> Success: Preview Visible
    Strategy2 --> Strategy3: Preview Not Visible
    
    Strategy3 --> Success: Placeholder Created
    
    Success --> Saving: Image Captured
    Saving --> Encoding: File Saved
    Encoding --> Sending: Base64 Encoded
    Sending --> Complete: Sent to AI
    
    Complete --> Idle: Done
    Success --> Error: Capture Failed
    Error --> Idle: Fallback to Placeholder
    
    note right of Strategy1
        Android Studio Preview APIs
        via Reflection
    end note
    
    note right of Strategy2
        Screenshot from
        Visible Preview Panel
    end note
    
    note right of Strategy3
        Enhanced Placeholder
        with Metadata
    end note
```

---

## Component Interaction Overview

```mermaid
graph TB
    subgraph "User Actions"
        RightClick[Right-Click Menu]
        SelectAction[Select 'Capture Preview']
    end
    
    subgraph "Action Layer"
        Action[CapturePreviewAction]
        Validation[Validate File Type]
    end
    
    subgraph "Service Layer"
        Service[ComposePreviewService]
        Capture[ComposePreviewCapture]
    end
    
    subgraph "Capture Engine"
        Finder[Preview Finder]
        Renderer[Preview Renderer]
        Capturer[Image Capturer]
    end
    
    subgraph "Strategies"
        API[API Strategy]
        Screenshot[Screenshot Strategy]
        Placeholder[Placeholder Strategy]
    end
    
    subgraph "Output"
        Images[Preview Images]
        AI[AI Analysis]
        Files[Saved Files]
    end
    
    RightClick --> SelectAction
    SelectAction --> Action
    Action --> Validation
    Validation --> Service
    Service --> Capture
    Capture --> Finder
    Capture --> Renderer
    Capture --> Capturer
    
    Renderer --> API
    Renderer --> Screenshot
    Renderer --> Placeholder
    
    API --> Images
    Screenshot --> Images
    Placeholder --> Images
    
    Images --> AI
    Images --> Files
    
    style Action fill:#e1f5ff
    style Service fill:#fff4e1
    style Capture fill:#ffe1f5
    style Images fill:#e1ffe1
    style AI fill:#ffe1e1
```

---

## Usage

These diagrams can be viewed in:
- **GitHub**: Mermaid diagrams render automatically in markdown files
- **VS Code**: Install "Markdown Preview Mermaid Support" extension
- **Online**: Copy code to [Mermaid Live Editor](https://mermaid.live)
- **Documentation**: Include in your project documentation

## Notes

- **Strategy Pattern**: The capture uses a fallback chain (API → Screenshot → Placeholder)
- **Service Pattern**: ComposePreviewService is a project-level service for lifecycle management
- **Reflection**: Strategy 1 uses reflection to access Android Studio internal APIs safely
- **Async Processing**: AI integration uses coroutines for non-blocking operations
- **Error Handling**: Each strategy gracefully fails and falls back to the next

