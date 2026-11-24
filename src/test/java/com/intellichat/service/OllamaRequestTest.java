package com.intellichat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.intellichat.model.ChatMessage;
import com.intellichat.model.ResponseStyle;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OllamaRequestTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final LLMApiService service = new LLMApiService(AIProviderConfig.ollama());

    @Test
    void usesTheConfiguredLocalModelAndEndpoint() {
        AIProviderConfig config = AIProviderConfig.ollama();
        assertEquals("http://127.0.0.1:11434/api/chat", config.getEndpointUrl());
        assertEquals("qwen3.5:9b", config.getModel());
        assertTrue(service.isConfigured());
    }

    @Test
    void buildsNativeOllamaRequestWithConversationContext() throws Exception {
        List<ChatMessage> history = List.of(
                ChatMessage.user("Explain interfaces"),
                ChatMessage.assistant("An interface defines a contract.", ResponseStyle.SIMPLE),
                ChatMessage.user("Show a Java example")
        );

        JsonNode request = mapper.readTree(service.buildOllamaRequestBody(history, ResponseStyle.SIMPLE));
        assertEquals("qwen3.5:9b", request.path("model").asText());
        assertEquals(4096, request.path("options").path("num_ctx").asInt());
        assertFalse(request.path("think").asBoolean(true));
        assertFalse(request.path("stream").asBoolean(true));
        assertEquals(2048, request.path("options").path("num_predict").asInt());
        assertEquals("system", request.path("messages").get(0).path("role").asText());
        assertEquals("user", request.path("messages").get(1).path("role").asText());
        assertEquals("assistant", request.path("messages").get(2).path("role").asText());
        assertEquals("Show a Java example", request.path("messages").get(3).path("content").asText());
    }

    @Test
    void parsesNativeOllamaContentAndRejectsEmptyOrMalformedJson() throws Exception {
        assertEquals("Hello from Qwen.", service.parseAssistantResponse(
                "{\"message\":{\"role\":\"assistant\",\"content\":\" Hello from Qwen. \"}}"));
        assertThrows(AIException.class, () -> service.parseAssistantResponse("{\"message\":{\"content\":\" \"}}"));
        assertThrows(AIException.class, () -> service.parseAssistantResponse("not json"));
    }
}
