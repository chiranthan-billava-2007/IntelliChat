package com.intellichat.service;

import java.util.Objects;

/**
 * Encapsulates the configuration parameters for connecting to an AI provider.
 * Supports environment variable resolution, custom endpoints, model selection, and key masking.
 */
public class AIProviderConfig {

    public static final String OLLAMA_DEFAULT_ENDPOINT = "http://127.0.0.1:11434/api/chat";
    public static final String OLLAMA_DEFAULT_MODEL = "qwen3.5:9b";
    public static final int OLLAMA_CONTEXT_LENGTH = 4096;
    public static final int OLLAMA_OUTPUT_TOKEN_LIMIT = 2048;
    public static final double OLLAMA_TEMPERATURE = 0.35;

    public enum ProviderType {
        MOCK("Mock AI (Offline Demo)", "Offline simulated AI assistant without requiring any API key"),
        GROQ("Groq (Fast / Free-tier)", "High-speed inference API with generous free tier (Llama 3.3)"),
        GEMINI("Google Gemini", "Google's Gemini 1.5/2.0 Flash models via official OpenAI-compatible endpoint"),
        OPENAI("OpenAI", "Official OpenAI ChatGPT API (e.g. gpt-4o-mini)"),
        OLLAMA("Ollama (Local Qwen)", "Local Qwen model via the Ollama chat API"),
        CUSTOM("Custom / Local Ollama", "Custom OpenAI-compatible HTTP endpoint (e.g. http://localhost:11434/v1)");

        private final String displayName;
        private final String description;

        ProviderType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    private final ProviderType providerType;
    private final String apiKey;
    private final String endpointUrl;
    private final String model;
    private final double temperature;

    public AIProviderConfig(ProviderType providerType, String apiKey, String endpointUrl, String model, double temperature) {
        this.providerType = Objects.requireNonNull(providerType, "ProviderType must not be null");
        this.apiKey = (apiKey != null) ? apiKey.trim() : "";
        this.endpointUrl = (endpointUrl != null) ? endpointUrl.trim() : "";
        this.model = (model != null) ? model.trim() : "";
        this.temperature = Math.max(0.0, Math.min(2.0, temperature));
    }

    /**
     * Resolves default provider config by checking system environment variables:
     * 1. GROQ_API_KEY
     * 2. GEMINI_API_KEY
     * 3. OPENAI_API_KEY
     * 4. INTELLICHAT_API_KEY
     * If none found, defaults to MOCK provider for seamless out-of-the-box operation.
     */
    public static AIProviderConfig fromEnvironment() {
        String requestedProvider = System.getenv("INTELLICHAT_PROVIDER");
        if (requestedProvider != null && requestedProvider.equalsIgnoreCase("ollama")) {
            return ollama();
        }

        // A model override is an explicit request to use the local Qwen/Ollama path.
        String localModel = System.getenv("OLLAMA_MODEL");
        if (localModel != null && !localModel.isBlank()) {
            return ollama();
        }

        String groqKey = System.getenv("GROQ_API_KEY");
        if (groqKey != null && !groqKey.isBlank()) {
            return groq(groqKey);
        }

        String geminiKey = System.getenv("GEMINI_API_KEY");
        if (geminiKey != null && !geminiKey.isBlank()) {
            return gemini(geminiKey);
        }

        String openAiKey = System.getenv("OPENAI_API_KEY");
        if (openAiKey != null && !openAiKey.isBlank()) {
            return openAI(openAiKey);
        }

        String generalKey = System.getenv("INTELLICHAT_API_KEY");
        if (generalKey != null && !generalKey.isBlank()) {
            // General key - default to Groq or Gemini
            return groq(generalKey);
        }

        return mock();
    }

    public static AIProviderConfig mock() {
        return new AIProviderConfig(ProviderType.MOCK, "", "", "mock-intellichat-v1", 0.7);
    }

    public static AIProviderConfig groq(String apiKey) {
        return new AIProviderConfig(
                ProviderType.GROQ,
                apiKey,
                "https://api.groq.com/openai/v1/chat/completions",
                "llama-3.3-70b-versatile",
                0.7
        );
    }

    public static AIProviderConfig gemini(String apiKey) {
        return new AIProviderConfig(
                ProviderType.GEMINI,
                apiKey,
                "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
                "gemini-1.5-flash",
                0.7
        );
    }

    public static AIProviderConfig openAI(String apiKey) {
        return new AIProviderConfig(
                ProviderType.OPENAI,
                apiKey,
                "https://api.openai.com/v1/chat/completions",
                "gpt-4o-mini",
                0.7
        );
    }

    public static AIProviderConfig ollama() {
        String model = System.getenv().getOrDefault("OLLAMA_MODEL", OLLAMA_DEFAULT_MODEL);
        return new AIProviderConfig(
                ProviderType.OLLAMA,
                "",
                OLLAMA_DEFAULT_ENDPOINT,
                model,
                0.7
        );
    }

    public static AIProviderConfig custom(String apiKey, String endpoint, String model) {
        return new AIProviderConfig(
                ProviderType.CUSTOM,
                apiKey,
                endpoint,
                model,
                0.7
        );
    }

    public ProviderType getProviderType() {
        return providerType;
    }

    public String getApiKey() {
        return apiKey;
    }

    public String getEndpointUrl() {
        return endpointUrl;
    }

    public String getModel() {
        return model;
    }

    public double getTemperature() {
        return temperature;
    }

    public boolean isMock() {
        return providerType == ProviderType.MOCK;
    }

    public boolean isLocal() {
        return providerType == ProviderType.OLLAMA || providerType == ProviderType.CUSTOM;
    }

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Returns a safely masked version of the API key for UI display (e.g. "sk-a1b2...9f8e").
     */
    public String getMaskedApiKey() {
        if (apiKey == null || apiKey.isBlank()) {
            return "Not set";
        }
        if (apiKey.length() <= 8) {
            return "••••••••";
        }
        return apiKey.substring(0, 4) + "••••••••" + apiKey.substring(apiKey.length() - 4);
    }

    @Override
    public String toString() {
        return providerType.getDisplayName() + " (" + model + ")";
    }
}
