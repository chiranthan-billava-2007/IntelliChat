package com.intellichat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.intellichat.model.ChatMessage;
import com.intellichat.model.ResponseStyle;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LLMApiServiceModelTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void geminiRequestCarriesTheConfiguredModelIdentifier() throws Exception {
        AIProviderConfig config = new AIProviderConfig(AIProviderConfig.ProviderType.GEMINI,
                "key", AIProviderConfig.GEMINI_ENDPOINT, "gemini-2.5-pro", 0.7);
        LLMApiService service = new LLMApiService(config);

        JsonNode body = mapper.readTree(service.buildRequestBody(List.of(ChatMessage.user("hi")), ResponseStyle.SIMPLE));
        assertEquals("gemini-2.5-pro", body.path("model").asText());
        assertEquals(AIProviderConfig.GEMINI_ENDPOINT, service.getConfig().getEndpointUrl());
    }

    @Test
    void defaultGeminiRequestUsesCurrentDefaultModel() throws Exception {
        LLMApiService service = new LLMApiService(AIProviderConfig.gemini("key"));
        JsonNode body = mapper.readTree(service.buildRequestBody(List.of(ChatMessage.user("hi")), ResponseStyle.SIMPLE));
        assertEquals(AIProviderConfig.GEMINI_DEFAULT_MODEL, body.path("model").asText());
    }
}
