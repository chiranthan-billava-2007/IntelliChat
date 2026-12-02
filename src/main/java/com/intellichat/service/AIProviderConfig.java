package com.intellichat.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Objects;
import java.util.Optional;

/**
 * Encapsulates the configuration parameters for connecting to an AI provider.
 * Supports environment variable resolution, saved user settings, custom endpoints, model selection, and key masking.
 */
public class AIProviderConfig {

    public static final String OLLAMA_DEFAULT_ENDPOINT = "http://127.0.0.1:11434/api/chat";
    public static final String OLLAMA_DEFAULT_MODEL = "qwen3.5:9b";
    public static final int OLLAMA_CONTEXT_LENGTH = 4096;
    public static final int OLLAMA_OUTPUT_TOKEN_LIMIT = 2048;
    public static final double OLLAMA_TEMPERATURE = 0.35;

    /** Google's OpenAI-compatible Gemini endpoint (unchanged). */
    public static final String GEMINI_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
    /**
     * Default Gemini model. gemini-1.5-flash has been retired by Google and returns HTTP 404,
     * so it must not be used as a default. Users may override it in API Settings.
     */
    public static final String GEMINI_DEFAULT_MODEL = "gemini-3.8-flash";

    public static final String GROQ_ENDPOINT = "https://api.groq.com/openai/v1/chat/completions";
    public static final String GROQ_DEFAULT_MODEL = "openai/gpt-oss-120b";
    public static final String OPENAI_ENDPOINT = "https://api.openai.com/v1/chat/completions";
    public static final String OPENAI_DEFAULT_MODEL = "gpt-4o-mini";
    public static final String OPENROUTER_ENDPOINT = "https://openrouter.ai/api/v1/chat/completions";
    /** A free model on OpenRouter that accepted a test request. Free models can change, so users may override it. */
    public static final String OPENROUTER_DEFAULT_MODEL = "nvidia/nemotron-3.5-lightning:free";
    public static final String CUSTOM_DEFAULT_ENDPOINT = "http://localhost:11434/v1/chat/completions";
    public static final String CUSTOM_DEFAULT_MODEL = "llama3";
    public static final String MOCK_ENDPOINT = "local://mock-service";
    public static final String MOCK_DEFAULT_MODEL = "mock-intellichat-v1";

    public enum ProviderType {
        MOCK("Mock AI (Offline Demo)", "Offline simulated AI assistant without requiring any API key"),
        GROQ("Groq (Fast / Free-tier)", "High-speed inference API with generous free tier (gpt-oss-120b)"),
        GEMINI("Google Gemini", "Google's Gemini Flash models via official OpenAI-compatible endpoint"),
        OPENAI("OpenAI", "Official OpenAI ChatGPT API (e.g. gpt-4o-mini)"),
        OPENROUTER("OpenRouter", "One API for many hosted models, including free ones (e.g. nvidia/nemotron-3.5-lightning:free)"),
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
     * Default endpoint URL for a provider, used when the user switches providers in API Settings.
     */
    public static String defaultEndpointFor(ProviderType type) {
        return switch (type) {
            case MOCK -> MOCK_ENDPOINT;
            case GROQ -> GROQ_ENDPOINT;
            case GEMINI -> GEMINI_ENDPOINT;
            case OPENAI -> OPENAI_ENDPOINT;
            case OPENROUTER -> OPENROUTER_ENDPOINT;
            case OLLAMA -> OLLAMA_DEFAULT_ENDPOINT;
            case CUSTOM -> CUSTOM_DEFAULT_ENDPOINT;
        };
    }

    /**
     * Default model identifier for a provider, used when the user switches providers in API Settings.
     */
    public static String defaultModelFor(ProviderType type) {
        return switch (type) {
            case MOCK -> MOCK_DEFAULT_MODEL;
            case GROQ -> GROQ_DEFAULT_MODEL;
            case GEMINI -> GEMINI_DEFAULT_MODEL;
            case OPENAI -> OPENAI_DEFAULT_MODEL;
            case OPENROUTER -> OPENROUTER_DEFAULT_MODEL;
            case OLLAMA -> OLLAMA_DEFAULT_MODEL;
            case CUSTOM -> CUSTOM_DEFAULT_MODEL;
        };
    }

    /**
     * Returns an error message describing why the given endpoint/model cannot be used, or {@code null} if valid.
     * The mock provider needs neither an endpoint nor a model identifier.
     */
    public static String validationError(ProviderType type, String endpoint, String model) {
        if (type == ProviderType.MOCK) {
            return null;
        }
        if (model == null || model.isBlank()) {
            return "Please enter a Model Identifier for " + type.getDisplayName() + ".";
        }
        if (endpoint == null || endpoint.isBlank()) {
            return "Please enter an API Endpoint URL.";
        }
        try {
            URI uri = new URI(endpoint.trim());
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
                return "The API Endpoint URL must start with http:// or https://.";
            }
            if (uri.getHost() == null) {
                return "The API Endpoint URL does not contain a host name.";
            }
        } catch (URISyntaxException e) {
            return "The API Endpoint URL is malformed: " + e.getMessage();
        }
        return null;
    }

    /**
     * Resolves the configuration used at application startup. A configuration saved from API Settings
     * takes precedence; its API key is read from the environment because keys are never written to disk.
     * If no usable saved configuration exists, the environment is inspected as before.
     */
    public static AIProviderConfig resolveStartup() {
        return resolveStartup(AIProviderSettingsStore.defaultStore(), ApiKeyVault.forCurrentPlatform());
    }

    /**
     * Key precedence for a saved provider: environment variable first, then the OS credential store.
     * A saved non-local provider with no key anywhere is still returned, so the chat reports the missing key
     * instead of silently switching to another provider.
     */
    static AIProviderConfig resolveStartup(AIProviderSettingsStore store, ApiKeyVault vault) {
        return resolveStartup(store, vault, System::getenv);
    }

    static AIProviderConfig resolveStartup(AIProviderSettingsStore store, ApiKeyVault vault,
                                           java.util.function.UnaryOperator<String> env) {
        Optional<AIProviderConfig> saved = store.load();
        if (saved.isPresent()) {
            AIProviderConfig s = saved.get();
            if (s.isMock() || s.isLocal()) {
                return s;
            }
            String key = environmentApiKeyFor(s.getProviderType(), env);
            if (key == null) {
                key = vault.read(s.getProviderType()).orElse(null);
            }
            return new AIProviderConfig(s.getProviderType(), key == null ? "" : key,
                    s.getEndpointUrl(), s.getModel(), s.getTemperature());
        }
        return fromEnvironment();
    }

    /**
     * Returns the API key from the environment that applies to the given provider, or {@code null} if none is set.
     * Provider-specific variables are checked first, then INTELLICHAT_API_KEY.
     */
    public static String environmentApiKeyFor(ProviderType type) {
        return environmentApiKeyFor(type, System::getenv);
    }

    static String environmentApiKeyFor(ProviderType type, java.util.function.UnaryOperator<String> env) {
        String specific = switch (type) {
            case GROQ -> env.apply("GROQ_API_KEY");
            case GEMINI -> env.apply("GEMINI_API_KEY");
            case OPENAI -> env.apply("OPENAI_API_KEY");
            case OPENROUTER -> env.apply("OPENROUTER_API_KEY");
            default -> null;
        };
        if (specific != null && !specific.isBlank()) {
            return specific.trim();
        }
        String general = env.apply("INTELLICHAT_API_KEY");
        return (general != null && !general.isBlank()) ? general.trim() : null;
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

        String openRouterKey = System.getenv("OPENROUTER_API_KEY");
        if (openRouterKey != null && !openRouterKey.isBlank()) {
            return openRouter(openRouterKey);
        }

        String generalKey = System.getenv("INTELLICHAT_API_KEY");
        if (generalKey != null && !generalKey.isBlank()) {
            // General key - default to Groq or Gemini
            return groq(generalKey);
        }

        return mock();
    }

    public static AIProviderConfig mock() {
        return new AIProviderConfig(ProviderType.MOCK, "", "", MOCK_DEFAULT_MODEL, 0.7);
    }

    public static AIProviderConfig groq(String apiKey) {
        return new AIProviderConfig(ProviderType.GROQ, apiKey, GROQ_ENDPOINT, GROQ_DEFAULT_MODEL, 0.7);
    }

    public static AIProviderConfig gemini(String apiKey) {
        return new AIProviderConfig(ProviderType.GEMINI, apiKey, GEMINI_ENDPOINT, GEMINI_DEFAULT_MODEL, 0.7);
    }

    public static AIProviderConfig openAI(String apiKey) {
        return new AIProviderConfig(ProviderType.OPENAI, apiKey, OPENAI_ENDPOINT, OPENAI_DEFAULT_MODEL, 0.7);
    }

    public static AIProviderConfig openRouter(String apiKey) {
        return new AIProviderConfig(ProviderType.OPENROUTER, apiKey, OPENROUTER_ENDPOINT, OPENROUTER_DEFAULT_MODEL, 0.7);
    }

    public static AIProviderConfig ollama() {
        String model = System.getenv().getOrDefault("OLLAMA_MODEL", OLLAMA_DEFAULT_MODEL);
        return new AIProviderConfig(ProviderType.OLLAMA, "", OLLAMA_DEFAULT_ENDPOINT, model, 0.7);
    }

    public static AIProviderConfig custom(String apiKey, String endpoint, String model) {
        return new AIProviderConfig(ProviderType.CUSTOM, apiKey, endpoint, model, 0.7);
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
