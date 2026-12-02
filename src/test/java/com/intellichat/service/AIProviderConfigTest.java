package com.intellichat.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AIProviderConfigTest {

    @Test
    void geminiDefaultsUseCurrentModelAndKeepOpenAiCompatibleEndpoint() {
        AIProviderConfig gemini = AIProviderConfig.gemini("key");
        assertEquals("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions", gemini.getEndpointUrl());
        assertEquals(AIProviderConfig.GEMINI_DEFAULT_MODEL, gemini.getModel());
        assertNotEquals("gemini-1.5-flash", gemini.getModel());
        assertEquals(AIProviderConfig.GEMINI_DEFAULT_MODEL, AIProviderConfig.defaultModelFor(AIProviderConfig.ProviderType.GEMINI));
    }

    @Test
    void everyProviderHasDefaultEndpointAndModel() {
        for (AIProviderConfig.ProviderType type : AIProviderConfig.ProviderType.values()) {
            assertNotNull(AIProviderConfig.defaultEndpointFor(type), type.name());
            assertFalse(AIProviderConfig.defaultModelFor(type).isBlank(), type.name());
        }
    }

    @Test
    void validationAcceptsGoodGeminiSettingsAndRejectsBadOnes() {
        String endpoint = AIProviderConfig.GEMINI_ENDPOINT;
        assertNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.GEMINI, endpoint, "gemini-2.5-pro"));
        assertNotNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.GEMINI, endpoint, "   "));
        assertNotNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.GEMINI, "", "gemini-2.5-flash"));
        assertNotNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.GEMINI, "ftp://example.com", "m"));
        assertNotNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.GEMINI, "http://", "m"));
        assertNotNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.GEMINI, "https://bad host/x", "m"));
    }

    @Test
    void mockProviderNeedsNoEndpointOrModel() {
        assertNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.MOCK, "", ""));
    }
}
