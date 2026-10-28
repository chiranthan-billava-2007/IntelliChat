package com.intellichat.service;

import com.intellichat.model.ChatMessage;
import com.intellichat.model.ResponseStyle;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Common contract for all AI service providers.
 * Demonstrates polymorphism and interface-driven design.
 * Enables interchangeable providers (MockAIService, LLMApiService for Groq, Gemini, OpenAI).
 */
public interface AIService {

    /**
     * Synchronously generates an AI response given message history and style.
     * Note: Should NOT be executed on the Swing Event Dispatch Thread (EDT).
     *
     * @param history Prior conversation messages for context
     * @param style   Desired response format (SIMPLE or DETAILED)
     * @return AI assistant reply text
     * @throws AIException if an error occurs during generation
     */
    String generateResponse(List<ChatMessage> history, ResponseStyle style) throws AIException;

    /**
     * Asynchronously generates an AI response returning a CompletableFuture.
     * Safe to invoke from any thread; work is dispatched to a background thread.
     *
     * @param history Prior conversation messages for context
     * @param style   Desired response format (SIMPLE or DETAILED)
     * @return CompletableFuture completing with AI assistant reply text
     */
    default CompletableFuture<String> generateResponseAsync(List<ChatMessage> history, ResponseStyle style) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return generateResponse(history, style);
            } catch (AIException e) {
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * Returns the human-readable name of the current provider.
     */
    String getProviderName();

    /**
     * Returns the active configuration of this AI service.
     */
    AIProviderConfig getConfig();

    /**
     * Tests connectivity and credential validity against the provider.
     *
     * @throws AIException if connection fails or credentials are rejected
     */
    void testConnection() throws AIException;

    /**
     * Checks if the service is properly configured with valid credentials or mock mode.
     */
    boolean isConfigured();
}
