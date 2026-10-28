package com.intellichat.service;

import com.intellichat.model.ChatMessage;
import com.intellichat.model.ResponseStyle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("MockAIService Tests")
class MockAIServiceTest {

    private MockAIService service;

    @BeforeEach
    void setUp() {
        service = new MockAIService();
    }

    @Test
    @DisplayName("Mock service returns configured status and name")
    void testBasicProperties() {
        assertTrue(service.isConfigured());
        assertNotNull(service.getProviderName());
        assertDoesNotThrow(() -> service.testConnection());
    }

    @Test
    @DisplayName("Throws AIException when history is empty")
    void testEmptyHistoryThrows() {
        assertThrows(AIException.class, () -> {
            service.generateResponse(Collections.emptyList(), ResponseStyle.SIMPLE);
        });
    }

    @Test
    @DisplayName("Generates simple response style")
    void testSimpleResponseStyle() throws Exception {
        List<ChatMessage> history = List.of(ChatMessage.user("Hello there!"));
        String response = service.generateResponse(history, ResponseStyle.SIMPLE);

        assertNotNull(response);
        assertFalse(response.isBlank());
        assertTrue(response.toLowerCase().contains("hello"));
    }

    @Test
    @DisplayName("Generates detailed response style for Java query")
    void testDetailedJavaResponse() throws Exception {
        List<ChatMessage> history = List.of(ChatMessage.user("Tell me about Java Swing and OOP architecture"));
        String response = service.generateResponse(history, ResponseStyle.DETAILED);

        assertNotNull(response);
        assertTrue(response.contains("###") || response.contains("IntelliChat"));
        assertTrue(response.contains("OOP") || response.contains("Swing"));
    }
}
