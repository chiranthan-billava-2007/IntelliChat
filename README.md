# IntelliChat

IntelliChat is a Java desktop chat application with a Swing interface, persistent local conversation history, and configurable AI providers. It can also run in a terminal when launched with `--cli` or in a headless environment.

## Requirements

- Java 21 or later
- Maven 3.9 or later

The project uses Jackson for JSON serialization and FlatLaf for the Swing look and feel. JUnit 5 is used by the test suite.

## Build and run

From the project directory:

```bash
mvn test
mvn package
java -jar target/intellichat.jar
```

To use the terminal interface:

```bash
java -jar target/intellichat.jar --cli
```

## Windows

1. Install a Java 21 JDK (for example, `winget install EclipseAdoptium.Temurin.21.JDK`), Git (`winget install Git.Git`) and Maven (`winget install Apache.Maven`). Open a new PowerShell window afterwards.
2. Clone and build the project:

```powershell
git clone https://github.com/chiranthan-billava-2007/IntelliChat.git
cd IntelliChat
mvn test
mvn package
java -jar target\intellichat.jar
```

To use an API key from Windows Credential Manager, open **API Settings**, enter the key, and click **Save Key Securely**. To use an environment variable instead, run `setx GEMINI_API_KEY "your-key"` (or the variable for your provider) and restart IntelliChat. Environment variables take precedence over saved keys.

Saving keys to Windows Credential Manager has not been verified on Windows yet. If it fails, use the environment variable and report the error.

## AI providers

The application starts with its offline Mock AI provider when no provider credentials are configured. The settings dialog supports Groq, Google Gemini, OpenAI, OpenRouter, Ollama, and custom OpenAI-compatible endpoints. API keys can be supplied through the corresponding environment variables (`GROQ_API_KEY`, `GEMINI_API_KEY`, `OPENAI_API_KEY`, `OPENROUTER_API_KEY`, or `INTELLICHAT_API_KEY`) or entered in the application settings. Do not commit credentials.

Ollama uses `http://127.0.0.1:11434/api/chat` and defaults to `qwen3.5:9b`. Set `INTELLICHAT_PROVIDER=ollama` to select it from the environment; `OLLAMA_MODEL` can override the model tag.

## Conversation data

Conversation history is stored as JSON files in `chat_history/` under the working directory. This local data is excluded from version control.

Provider settings (provider, endpoint, model) are saved to `~/.intellichat/provider-settings.properties` (`%USERPROFILE%\\.intellichat\\` on Windows). API keys are never written to that file.
