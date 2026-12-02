package com.intellichat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.intellichat.model.ChatMessage;
import com.intellichat.model.ResponseStyle;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Production implementation of AIService connecting to modern LLM APIs over HTTP.
 * Utilizes standard Java HttpClient and Jackson for JSON marshalling.
 * Compatible with OpenAI-compatible endpoints including Groq, Google Gemini, OpenAI, and Local Ollama.
 */
public class LLMApiService implements AIService {

    private static final Logger LOGGER = Logger.getLogger(LLMApiService.class.getName());
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(120);

    private final AIProviderConfig config;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public LLMApiService(AIProviderConfig config, HttpClient httpClient, ObjectMapper objectMapper) {
        this.config = Objects.requireNonNull(config, "AIProviderConfig must not be null");
        this.httpClient = (httpClient != null) ? httpClient : createDefaultHttpClient();
        this.objectMapper = (objectMapper != null) ? objectMapper : new ObjectMapper();
    }

    public LLMApiService(AIProviderConfig config) {
        this(config, null, null);
    }

    private static HttpClient createDefaultHttpClient() {
        return HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public String generateResponse(List<ChatMessage> history, ResponseStyle style) throws AIException {
        if (!config.isLocal() && !isConfigured()) {
            throw new AIException(
                    AIException.ErrorType.CONFIGURATION_ERROR,
                    "API key is not configured for provider: " + config.getProviderType().getDisplayName(),
                    -1,
                    "Open 'API Settings' in the app or export " + config.getProviderType().name() + "_API_KEY in your shell."
            );
        }

        if (history == null || history.isEmpty()) {
            throw new AIException(AIException.ErrorType.EMPTY_INPUT, "Cannot send an empty message history.");
        }

        String requestBody = config.getProviderType() == AIProviderConfig.ProviderType.OLLAMA
                ? buildOllamaRequestBody(history, style)
                : buildRequestBody(history, style);

        HttpRequest.Builder requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(config.getEndpointUrl()))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("User-Agent", "IntelliChat-Desktop/1.0")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody));
        if (config.getProviderType() != AIProviderConfig.ProviderType.OLLAMA && config.hasApiKey()) {
            requestBuilder.header("Authorization", "Bearer " + config.getApiKey());
        }
        HttpRequest request = requestBuilder.build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int statusCode = response.statusCode();
            String responseBody = response.body();

            if (statusCode >= 200 && statusCode < 300) {
                return parseAssistantResponse(responseBody);
            } else {
                handleHttpError(statusCode, responseBody);
                throw new AIException(AIException.ErrorType.API_ERROR, "Unexpected status: " + statusCode, statusCode, null);
            }
        } catch (HttpTimeoutException e) {
            throw new AIException(
                    AIException.ErrorType.NETWORK_ERROR,
                    "Request timed out waiting for AI response (" + REQUEST_TIMEOUT.toSeconds() + "s).",
                    -1,
                    config.getProviderType() == AIProviderConfig.ProviderType.OLLAMA
                            ? "The local model may need more time. Try again or use a smaller model."
                            : "The model server may be experiencing high load. Try again or switch to a faster model.",
                    e
            );
        } catch (IOException e) {
            throw new AIException(
                    AIException.ErrorType.NETWORK_ERROR,
                    "Network error connecting to " + config.getEndpointUrl() + ": " + e.getMessage(),
                    -1,
                    config.getProviderType() == AIProviderConfig.ProviderType.OLLAMA
                            ? "Make sure Ollama is running and serving " + config.getEndpointUrl() + "."
                            : "Check your internet connection, proxy, or DNS settings.",
                    e
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AIException(AIException.ErrorType.NETWORK_ERROR, "Request was interrupted.", e);
        }
    }

    String buildRequestBody(List<ChatMessage> history, ResponseStyle style) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", config.getModel());
        root.put("temperature", config.getTemperature());
        root.put("max_tokens", (style == ResponseStyle.SIMPLE) ? 512 : 2048);

        ArrayNode messagesArray = root.putArray("messages");

        // 1. System Prompt for Style and Persona
        ObjectNode systemMsg = messagesArray.addObject();
        systemMsg.put("role", "system");
        String instruction = (style != null) ? style.getSystemInstruction() : ResponseStyle.DETAILED.getSystemInstruction();
        systemMsg.put("content", instruction);

        // 2. Conversation History (limit context to last 20 messages for efficiency)
        int startIdx = Math.max(0, history.size() - 20);
        for (int i = startIdx; i < history.size(); i++) {
            ChatMessage msg = history.get(i);
            if (msg.getContent().isBlank()) continue;

            ObjectNode msgNode = messagesArray.addObject();
            msgNode.put("role", msg.getRole().name().toLowerCase());
            msgNode.put("content", msg.getContent());
        }

        return root.toString();
    }

    String buildOllamaRequestBody(List<ChatMessage> history, ResponseStyle style) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("model", config.getModel());
        root.put("think", false);
        root.put("stream", false);
        ObjectNode options = root.putObject("options");
        options.put("num_ctx", AIProviderConfig.OLLAMA_CONTEXT_LENGTH);
        options.put("num_predict", AIProviderConfig.OLLAMA_OUTPUT_TOKEN_LIMIT);
        options.put("temperature", AIProviderConfig.OLLAMA_TEMPERATURE);

        ArrayNode messagesArray = root.putArray("messages");
        ObjectNode systemMessage = messagesArray.addObject();
        systemMessage.put("role", "system");
        String instruction = style != null ? style.getSystemInstruction() : ResponseStyle.DETAILED.getSystemInstruction();
        systemMessage.put("content", instruction);

        int startIdx = Math.max(0, history.size() - 20);
        for (int i = startIdx; i < history.size(); i++) {
            ChatMessage message = history.get(i);
            if (message.getContent().isBlank() || message.isSystem()) continue;
            ObjectNode messageNode = messagesArray.addObject();
            messageNode.put("role", message.isUser() ? "user" : "assistant");
            messageNode.put("content", message.getContent());
        }
        return root.toString();
    }

    String parseAssistantResponse(String responseJson) throws AIException {
        try {
            JsonNode root = objectMapper.readTree(responseJson);
            if (config.getProviderType() == AIProviderConfig.ProviderType.OLLAMA) {
                String content = root.path("message").path("content").asText("").trim();
                if (!content.isBlank()) return content;
                throw new AIException(
                        AIException.ErrorType.INVALID_RESPONSE,
                        "Ollama returned an empty response.",
                        200,
                        "Check that the selected model is installed and available in Ollama."
                );
            }
            JsonNode choices = root.path("choices");

            if (choices.isArray() && !choices.isEmpty()) {
                JsonNode messageNode = choices.get(0).path("message");
                String content = messageNode.path("content").asText("");
                if (!content.isBlank()) {
                    return content.trim();
                }
            }

            // Fallback for native Gemini format if using generateContent endpoint
            JsonNode candidates = root.path("candidates");
            if (candidates.isArray() && !candidates.isEmpty()) {
                JsonNode parts = candidates.get(0).path("content").path("parts");
                if (parts.isArray() && !parts.isEmpty()) {
                    String text = parts.get(0).path("text").asText("");
                    if (!text.isBlank()) {
                        return text.trim();
                    }
                }
            }

            throw new AIException(
                    AIException.ErrorType.INVALID_RESPONSE,
                    "Received empty or unrecognizable message structure from AI provider.",
                    200,
                    "Provider response: " + redact(responseJson.length() > 200 ? responseJson.substring(0, 200) + "..." : responseJson)
            );
        } catch (IOException e) {
            throw new AIException(
                    AIException.ErrorType.INVALID_RESPONSE,
                    "Failed to parse JSON response from AI provider: " + e.getMessage(),
                    200,
                    "Check if the provider endpoint returned valid JSON.",
                    e
            );
        }
    }

    private void handleHttpError(int statusCode, String responseBody) throws AIException {
        String errorDetail = extractErrorMessage(responseBody);
        LOGGER.log(Level.WARNING, "API Error {0}: {1}", new Object[]{statusCode, errorDetail});

        switch (statusCode) {
            case 401:
                if (config.getProviderType() == AIProviderConfig.ProviderType.OLLAMA) {
                    throw new AIException(
                            AIException.ErrorType.AUTHENTICATION_ERROR,
                            "The local model server rejected the request (HTTP 401).",
                            statusCode,
                            "Verify Ollama is running and that the endpoint is " + config.getEndpointUrl() + ". Local Ollama does not use an API key.",
                            null
                    );
                }
                throw new AIException(
                        AIException.ErrorType.AUTHENTICATION_ERROR,
                        "Authentication failed: Invalid or expired API key.",
                        statusCode,
                        "Verify your API key in 'API Settings' or renew your credentials.",
                        null
                );
            case 403:
                throw new AIException(
                        AIException.ErrorType.AUTHENTICATION_ERROR,
                        "Access forbidden: " + errorDetail,
                        statusCode,
                        "Ensure your API account has access to model '" + config.getModel() + "'.",
                        null
                );
            case 429:
                throw new AIException(
                        AIException.ErrorType.RATE_LIMIT_EXCEEDED,
                        "Rate limit reached: " + errorDetail,
                        statusCode,
                        "You have exceeded your requests per minute. Wait a few seconds before trying again.",
                        null
                );
            case 404:
                throw new AIException(
                        AIException.ErrorType.CONFIGURATION_ERROR,
                        "Model or endpoint not found (" + config.getModel() + ").",
                        statusCode,
                        config.getProviderType() == AIProviderConfig.ProviderType.OLLAMA
                                ? "Check that Ollama is running at " + config.getEndpointUrl() + " and that the model is installed (ollama list)."
                                : "Check that the model name and endpoint URL are spelled correctly.",
                        null
                );
            case 500:
            case 502:
            case 503:
            case 504:
                throw new AIException(
                        AIException.ErrorType.API_ERROR,
                        "AI service provider server error (" + statusCode + "): " + errorDetail,
                        statusCode,
                        "The upstream AI provider is experiencing issues. Please try again shortly.",
                        null
                );
            default:
                throw new AIException(
                        AIException.ErrorType.API_ERROR,
                        "API request failed with HTTP " + statusCode + ": " + errorDetail,
                        statusCode,
                        "Check provider documentation for error details.",
                        null
                );
        }
    }

    private String extractErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "No error details returned";
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode error = root.path("error");
            if (!error.isMissingNode()) {
                String message = error.path("message").asText();
                if (!message.isBlank()) {
                    return redact(message);
                }
            }
        } catch (Exception ignored) {
        }
        return redact((responseBody.length() > 250) ? responseBody.substring(0, 247) + "..." : responseBody);
    }

    /**
     * Removes the API key from any text that may reach an error message or log, such as an echoed
     * request or provider error body. Keys must never appear in user-visible output.
     */
    String redact(String text) {
        if (text == null || !config.hasApiKey()) {
            return text;
        }
        return text.replace(config.getApiKey(), "[REDACTED]");
    }

    @Override
    public void testConnection() throws AIException {
        if (!config.isLocal() && !isConfigured()) {
            throw new AIException(AIException.ErrorType.CONFIGURATION_ERROR, "API key is missing.");
        }
        // Send a minimal prompt to verify credentials and reachability
        List<ChatMessage> testHistory = List.of(ChatMessage.user("ping"));
        generateResponse(testHistory, ResponseStyle.SIMPLE);
    }

    @Override
    public String getProviderName() {
        return config.getProviderType().getDisplayName() + " [" + config.getModel() + "]";
    }

    @Override
    public AIProviderConfig getConfig() {
        return config;
    }

    @Override
    public boolean isConfigured() {
        // Local providers authenticate through the local model server, not an API key.
        return config.isLocal() || config.hasApiKey();
    }
}
