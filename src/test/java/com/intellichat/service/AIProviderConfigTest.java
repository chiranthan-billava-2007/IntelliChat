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
    void groqDefaultUsesAModelTheGroqApiServes() {
        // llama-3.3-70b-versatile returns 404 (model_not_found) for current Groq keys.
        assertEquals("openai/gpt-oss-120b", AIProviderConfig.groq("key").getModel());
        assertNotEquals("llama-3.3-70b-versatile", AIProviderConfig.groq("key").getModel());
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
    void openRouterUsesItsOpenAiCompatibleEndpointAndAFreeDefaultModel() {
        AIProviderConfig openRouter = AIProviderConfig.openRouter("key");
        assertEquals("https://openrouter.ai/api/v1/chat/completions", openRouter.getEndpointUrl());
        assertEquals("nvidia/nemotron-3.5-lightning:free", openRouter.getModel());
        assertEquals(AIProviderConfig.ProviderType.OPENROUTER, openRouter.getProviderType());
        assertNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.OPENROUTER,
                AIProviderConfig.OPENROUTER_ENDPOINT, "openai/gpt-4o-mini"));
    }

    @Test
    void mockProviderNeedsNoEndpointOrModel() {
        assertNull(AIProviderConfig.validationError(AIProviderConfig.ProviderType.MOCK, "", ""));
    }
}
