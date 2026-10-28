# IntelliChat — AI-Powered Desktop Assistant

> **Java AAT Mini-Project**  
> A desktop AI assistant built in Java with Swing, Java `HttpClient`, Jackson JSON persistence, and replaceable LLM API integration.

---

## 🌟 Overview

**IntelliChat** is a desktop conversational assistant inspired by ChatGPT. It features a responsive Java Swing user interface, asynchronous background processing to maintain smooth GUI responsiveness, local conversation history persistence using Jackson JSON serialization, and interchangeable AI service providers (Groq, Google Gemini, OpenAI, Local Ollama, and an offline Mock AI).

---

## 🚀 Key Features

1. **Modern, Clean Chat Interface**:
   - Styled with FlatLaf (Dark and Light theme toggle).
   - Distinct chat bubbles for user vs. AI with avatar badges, formatted timestamps, and response style tags.
   - Code blocks rendered with monospaced styling and dark backgrounds.
   - One-click copy-to-clipboard button on every message.

2. **Intuitive Messaging**:
   - Send messages with the **Send** button or by pressing **Enter**.
   - **Shift + Enter** inserts a multi-line newline.
   - Empty input validation prevents accidental blank requests.

3. **Conversation Management**:
   - **New Chat**: Starts a fresh conversation at any time (**Ctrl + N**).
   - **Clear Chat**: Clears current messages with confirmation (**Ctrl + L**).
   - **Auto-Titling**: Conversations are automatically named based on the user's initial prompt.
   - **Rename & Delete**: Right-click context menu on sidebar conversations to rename or delete.

4. **Local History Persistence**:
   - Conversations are automatically persisted to local JSON files (`./chat_history/<sessionId>.json`) using Jackson.
   - History is reloaded and displayed in the sidebar on startup, sorted by most recent activity.

5. **Response Styles**:
   - **Simple & Concise**: Short, direct, fluff-free responses for quick answers.
   - **Detailed & In-Depth**: Structured, comprehensive explanations with examples and code blocks.

6. **Responsive GUI & Loading Indicator**:
   - Background tasks run asynchronously on worker threads.
   - Never blocks Swing's Event Dispatch Thread (EDT).
   - Animated typing indicator (`🤖 IntelliChat is thinking...`) during request generation.

7. **Multi-Provider AI Architecture & Mock Fallback**:
   - **Mock AI (Offline Demo)**: Works immediately out of the box without network or API keys.
   - **Groq (Recommended Free Tier)**: Ultra-fast Llama 3.3 models via official API.
   - **Google Gemini**: Gemini 1.5/2.0 Flash models via official OpenAI-compatible endpoint.
   - **OpenAI**: ChatGPT models (`gpt-4o-mini`, `gpt-4o`).
   - **Custom / Local Ollama**: Connect to local models running on `localhost:11434`.

8. **Secure API Key Handling**:
   - Keys are loaded from environment variables (`GROQ_API_KEY`, `GEMINI_API_KEY`, `OPENAI_API_KEY`, `INTELLICHAT_API_KEY`) or configured via the in-app **API Settings** dialog.
   - Keys are kept in-memory and never hardcoded or committed to version control.

9. **Comprehensive Error Handling**:
   - Graceful recovery from HTTP 401 (invalid key), 429 (rate limits), 500 (provider error), network timeouts, and JSON parse errors.
   - User-friendly dialogs with actionable troubleshooting tips.

---

## 🏛️ Architecture & OOP Design

The codebase strictly adheres to clean OOP principles and separation of concerns under `com.intellichat`:

```
com.intellichat
├── Main.java                        # Entry point (Swing launch & CLI fallback)
├── model
│   ├── MessageRole.java             # Enum: USER, ASSISTANT, SYSTEM
│   ├── ResponseStyle.java           # Enum: SIMPLE, DETAILED (with prompt templates)
│   ├── ChatMessage.java             # Encapsulated message data (Jackson serialized)
│   └── ChatSession.java             # Encapsulated session holding message collections
├── service
│   ├── AIService.java               # Interface contract for AI providers
│   ├── AIProviderConfig.java        # Provider configuration & env resolution
│   ├── AIException.java             # Custom domain exception with error types & tips
│   ├── MockAIService.java           # Offline mock AI implementation
│   └── LLMApiService.java           # HTTP (java.net.http) & Jackson LLM client
├── storage
│   ├── ChatStorage.java             # Persistence interface abstraction
│   ├── ChatHistoryService.java      # Jackson JSON file implementation with atomic writes
│   └── StorageException.java        # Custom persistence exception
├── manager
│   ├── ChatManager.java             # Central coordinator & background executor
│   └── ChatEventListener.java       # Observer pattern interface for UI updates
└── ui
    ├── ChatWindow.java              # Main JFrame with sidebar and split view
    ├── MessageBubblePanel.java      # Custom JPanel for styled chat bubbles
    ├── TypingIndicatorPanel.java    # Animated loading indicator
    ├── SessionListRenderer.java     # ListCellRenderer for sidebar session items
    ├── SettingsDialog.java          # Dialog for API key & provider configuration
    └── MarkdownRenderer.java        # Converts Markdown to Swing-safe styled HTML
```

### OOP Principles Demonstrated:
- **Encapsulation**: Private fields with validation, immutability in `ChatMessage`, and defensive copying (`Collections.unmodifiableList(messages)` in `ChatSession`).
- **Interfaces & Abstraction**: `AIService` decouples AI logic; `ChatStorage` decouples storage implementation; `ChatEventListener` decouples UI via the Observer pattern.
- **Polymorphism**: `ChatManager` communicates with `AIService` polymorphically—seamlessly alternating between `MockAIService` and `LLMApiService` at runtime.
- **Inheritance**: Subclassing `JPanel` (`MessageBubblePanel`, `TypingIndicatorPanel`), `JDialog` (`SettingsDialog`), and `Exception` (`AIException`, `StorageException`).
- **Collections Framework**: `List<ChatMessage>`, `DefaultListModel<ChatSession>`, `CopyOnWriteArrayList<ChatEventListener>`, sorting with `Comparator.comparing()`.
- **Concurrency & Concurrency Safety**: Heavy network requests run on a background `ExecutorService`; all UI mutations are strictly dispatched to Swing's EDT via `SwingUtilities.invokeLater()`.

---

## 💻 Environment & Prerequisites

- **OS**: Linux (Ubuntu 24.04/26.04 or any modern distribution), macOS, or Windows
- **Java**: OpenJDK 21 or OpenJDK 25 (Java 25 verified)
- **Build Tool**: Maven 3.9+ (included via `./mvnw` wrapper in repository)
- **JSON**: Jackson Databind 2.18
- **UI Look and Feel**: FlatLaf 3.5

---

## 🛠️ Build and Run Guide

### 1. Clone & Navigate to Project
```bash
cd /home/chiranthan/IntelliChat
```

### 2. Compile the Project
```bash
./mvnw compile
```

### 3. Run Unit Tests (21 automated tests)
```bash
./mvnw test
```

### 4. Run the Application

#### Option A: Run via Maven (Desktop GUI)
```bash
./mvnw exec:java
```

#### Option B: Build and Run Fat JAR
```bash
./mvnw package
java -jar target/intellichat.jar
```

#### Option C: Run in Terminal CLI Mode (Headless / Server Mode)
If running on a remote headless server or if you prefer a console interface:
```bash
java -jar target/intellichat.jar --cli
```

---

## 🔑 AI Provider & API Key Setup

IntelliChat is fully functional immediately upon launch using the **Mock AI Service**. To connect live LLM APIs:

### Provider Comparison

| Provider | Model | Free Tier? | Endpoint |
|---|---|---|---|
| **Mock AI** | `mock-intellichat-v1` | **100% Free / Offline** | Local simulation |
| **Groq** *(Recommended)* | `llama-3.3-70b-versatile` | Free tier available | `api.groq.com/openai/v1/chat/completions` |
| **Google Gemini** | `gemini-1.5-flash` | Free tier in AI Studio | `generativelanguage.googleapis.com` |
| **OpenAI** | `gpt-4o-mini` | Paid / Trial | `api.openai.com/v1/chat/completions` |
| **Local Ollama** | `llama3` | Free (runs locally) | `http://localhost:11434/v1/chat/completions` |

### Setting Environment Variables (Optional)
You can configure your API key before launching:

```bash
# For Groq (Recommended free tier):
export GROQ_API_KEY="gsk_your_groq_api_key_here"

# Or for Google Gemini:
export GEMINI_API_KEY="AIzaSy_your_gemini_key_here"

# Or for OpenAI:
export OPENAI_API_KEY="sk_your_openai_key_here"

# Then run:
./mvnw exec:java
```

### In-App Settings Dialog
You can also set or change your API key anytime without restarting:
1. Click **⚙️ API Settings** in the bottom-left sidebar (or press **Ctrl + ,**).
2. Select your provider (**Groq**, **Google Gemini**, **OpenAI**, or **Mock AI**).
3. Paste your API key (click *Show API key* to verify).
4. Click **Test Connection** to verify your key and endpoint.
5. Click **Save & Apply**.

---

## 📂 Storage & History Location

- All conversations are saved automatically in `./chat_history/`.
- Each file is named `<uuid>.json` and formatted with human-readable indentation.
- To reset or backup your history, simply copy or delete the files in `./chat_history/`.

---

## 🧪 Automated Test Suite

The project includes 21 unit tests covering all components:
- `ChatMessageTest`: Factory methods, encapsulation, role mapping, and Jackson serialization.
- `ChatSessionTest`: Title auto-generation, unmodifiable list immutability, clear operations, and JSON round-trips.
- `MockAIServiceTest`: Simple vs Detailed style responses, time responses, and error handling.
- `ChatHistoryServiceTest`: Saving, reloading, ordering by date, deleting, and atomic writes.
- `ChatManagerTest`: Session creation, switching, clearing, listener event notifications, and async message generation.

Run all tests anytime:
```bash
./mvnw test
```

---

## 👥 Author & Academic Context
- **Project**: IntelliChat — An AI-Powered Conversational Assistant Using Java
- **Coursework**: Java AAT Mini-Project
- **Runtime**: OpenJDK 25 / Ubuntu Linux
