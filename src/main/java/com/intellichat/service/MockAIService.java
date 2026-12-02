package com.intellichat.service;

import com.intellichat.model.ChatMessage;
import com.intellichat.model.ResponseStyle;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Random;

/**
 * High-fidelity Mock AI Service for offline demonstrations, testing, and evaluation
 * without requiring external network connectivity or paid API keys.
 * Demonstrates polymorphism as an AIService implementation.
 */
public class MockAIService implements AIService {

    private final AIProviderConfig config;
    private final Random random = new Random();

    public MockAIService(AIProviderConfig config) {
        this.config = (config != null) ? config : AIProviderConfig.mock();
    }

    public MockAIService() {
        this(AIProviderConfig.mock());
    }

    @Override
    public String generateResponse(List<ChatMessage> history, ResponseStyle style) throws AIException {
        if (history == null || history.isEmpty()) {
            throw new AIException(AIException.ErrorType.EMPTY_INPUT, "Cannot generate response for empty conversation history.");
        }

        // Simulate realistic network / processing delay (500ms - 1000ms)
        try {
            int simulatedDelay = 500 + random.nextInt(500);
            Thread.sleep(simulatedDelay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AIException(AIException.ErrorType.NETWORK_ERROR, "Mock request was interrupted.", e);
        }

        ChatMessage lastUserMsg = null;
        for (int i = history.size() - 1; i >= 0; i--) {
            if (history.get(i).isUser()) {
                lastUserMsg = history.get(i);
                break;
            }
        }

        String prompt = (lastUserMsg != null) ? lastUserMsg.getContent().trim() : "";
        if (prompt.isBlank()) {
            throw new AIException(AIException.ErrorType.EMPTY_INPUT, "User prompt is empty.");
        }

        return buildMockResponse(prompt, style);
    }

    private String buildMockResponse(String prompt, ResponseStyle style) {
        String lower = prompt.toLowerCase();
        boolean isDetailed = (style == ResponseStyle.DETAILED);

        // Greetings
        if (lower.matches(".*\\b(hi|hello|hey|greetings|good morning|good evening)\\b.*")) {
            if (isDetailed) {
                return "Hello! I am **IntelliChat AI** (running in offline demonstration mode).\n\n"
                        + "Here is what I can help you with:\n"
                        + "- **General Knowledge & Concepts**: Ask me questions about computer science, math, or history.\n"
                        + "- **Java & Swing Development**: I can explain OOP principles, Swing concurrency with `SwingWorker`, and clean architecture.\n"
                        + "- **Live LLM Integration**: You can connect real models (Google Gemini, Groq gpt-oss, or OpenAI) anytime by clicking **API Settings** below or configuring your environment variables.\n\n"
                        + "*How can I assist you today?*";
            } else {
                return "Hello! I'm IntelliChat AI (offline demo mode). How can I assist you today?";
            }
        }

        // Time / Date
        if (lower.contains("time") || lower.contains("date") || lower.contains("today")) {
            String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy 'at' hh:mm:ss a"));
            if (isDetailed) {
                return "### System Date & Time\n\n"
                        + "The current local date and time is:\n"
                        + "> **" + now + "**\n\n"
                        + "This was retrieved from your local Java `LocalDateTime` runtime environment.";
            } else {
                return "The current date and time is: " + now;
            }
        }

        // Java / Project / OOP questions
        if (lower.contains("java") || lower.contains("swing") || lower.contains("oop") || lower.contains("architecture")) {
            if (isDetailed) {
                return "### IntelliChat Architecture & Java OOP Principles\n\n"
                        + "IntelliChat is designed following industry standard clean architecture:\n\n"
                        + "1. **Encapsulation**: Models like `ChatMessage` and `ChatSession` safeguard internal state using immutable fields and unmodifiable collections (`Collections.unmodifiableList`).\n"
                        + "2. **Polymorphism**: The `AIService` interface allows seamless substitution between `MockAIService` and `LLMApiService` without touching UI code.\n"
                        + "3. **Concurrency on EDT**: Network requests and LLM HTTP calls never block Java Swing's Event Dispatch Thread. Concurrency is handled cleanly via `CompletableFuture` and `SwingUtilities.invokeLater`.\n"
                        + "4. **Persistence**: `ChatHistoryService` saves and reloads conversations in JSON format using Jackson Databind with atomic file writes.\n\n"
                        + "```java\n"
                        + "// Example: Safe asynchronous background dispatch\n"
                        + "chatManager.sendMessage(prompt, style)\n"
                        + "    .thenAccept(reply -> SwingUtilities.invokeLater(() -> display(reply)))\n"
                        + "    .exceptionally(ex -> SwingUtilities.invokeLater(() -> showError(ex)));\n"
                        + "```";
            } else {
                return "IntelliChat uses Java 25, Swing, Jackson, and clean OOP architecture (Encapsulation, Polymorphism via AIService, and non-blocking background workers).";
            }
        }

        // API Key / Provider help
        if (lower.contains("key") || lower.contains("api") || lower.contains("gemini") || lower.contains("groq")) {
            if (isDetailed) {
                return "### How to Connect a Live LLM API\n\n"
                        + "IntelliChat supports several AI providers with free or trial tiers:\n\n"
                        + "- **Groq (Recommended Free Tier)**: Ultra-fast open models (e.g. gpt-oss-120b). Get a free API key at `https://console.groq.com/keys`.\n"
                        + "- **Google Gemini**: Get an API key at Google AI Studio (`https://aistudio.google.com/`).\n"
                        + "- **OpenAI**: Connect standard OpenAI ChatGPT models.\n\n"
                        + "**Setup Methods:**\n"
                        + "1. Click the **API Settings ⚙️** button in the bottom left of this window.\n"
                        + "2. Or set an environment variable before launching:\n"
                        + "   `export GROQ_API_KEY=\"gsk_...\"` or `export GEMINI_API_KEY=\"AIza...\"`";
            } else {
                return "To connect live AI, click 'API Settings' in the sidebar or export GROQ_API_KEY / GEMINI_API_KEY in your terminal.";
            }
        }

        // Default query fallback
        if (isDetailed) {
            return "### IntelliChat AI Response (Mock Mode)\n\n"
                    + "You asked: *\"" + prompt + "\"*\n\n"
                    + "**Response Details:**\n"
                    + "- **Response Style:** Detailed & In-Depth\n"
                    + "- **Context:** Analyzed in offline mode\n"
                    + "- **Status:** System operational\n\n"
                    + "This is a demonstration response generated by `MockAIService`. To receive dynamic answers directly from frontier models like Gemini 3.8, Groq gpt-oss-120b, or GPT-4o, configure your API key in **API Settings** ⚙️.\n\n"
                    + "> *\"Artificial intelligence is not just about answers; it's about asking better questions.\"*";
        } else {
            return "[Mock AI] Received your message: \"" + prompt + "\". Switch to live API in Settings for dynamic LLM responses.";
        }
    }

    @Override
    public String getProviderName() {
        return "Mock AI Service (Offline Demo)";
    }

    @Override
    public AIProviderConfig getConfig() {
        return config;
    }

    @Override
    public void testConnection() {
        // Mock service is always available
    }

    @Override
    public boolean isConfigured() {
        return true;
    }
}
