package com.intellichat.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ChatMessage Model Tests")
class ChatMessageTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("Factory methods create valid user, assistant, and system messages")
    void testFactoryMethods() {
        ChatMessage userMsg = ChatMessage.user("Hello, world!");
        assertNotNull(userMsg.getId());
        assertEquals(MessageRole.USER, userMsg.getRole());
        assertEquals("Hello, world!", userMsg.getContent());
        assertNotNull(userMsg.getTimestamp());
        assertTrue(userMsg.isUser());
        assertFalse(userMsg.isAssistant());

        ChatMessage aiMsg = ChatMessage.assistant("Greetings!", ResponseStyle.DETAILED);
        assertEquals(MessageRole.ASSISTANT, aiMsg.getRole());
        assertEquals(ResponseStyle.DETAILED, aiMsg.getStyle());
        assertTrue(aiMsg.isAssistant());

        ChatMessage sysMsg = ChatMessage.system("System prompt initialized");
        assertEquals(MessageRole.SYSTEM, sysMsg.getRole());
        assertTrue(sysMsg.isSystem());
    }

    @Test
    @DisplayName("ChatMessage serializes and deserializes accurately with Jackson")
    void testJsonSerializationRoundTrip() throws Exception {
        ChatMessage original = new ChatMessage(
                "msg-123",
                MessageRole.ASSISTANT,
                "Test content with code: `int x = 42;`",
                Instant.parse("2026-10-28T10:00:00Z"),
                ResponseStyle.SIMPLE
        );

        String json = objectMapper.writeValueAsString(original);
        assertNotNull(json);
        assertTrue(json.contains("msg-123"));
        assertTrue(json.contains("ASSISTANT"));

        ChatMessage deserialized = objectMapper.readValue(json, ChatMessage.class);
        assertEquals(original.getId(), deserialized.getId());
        assertEquals(original.getRole(), deserialized.getRole());
        assertEquals(original.getContent(), deserialized.getContent());
        assertEquals(original.getTimestamp(), deserialized.getTimestamp());
        assertEquals(original.getStyle(), deserialized.getStyle());
    }

    @Test
    @DisplayName("MessageRole parses strings safely with case insensitivity")
    void testMessageRoleParsing() {
        assertEquals(MessageRole.USER, MessageRole.fromString("USER"));
        assertEquals(MessageRole.USER, MessageRole.fromString("user"));
        assertEquals(MessageRole.SYSTEM, MessageRole.fromString("system"));
        assertEquals(MessageRole.ASSISTANT, MessageRole.fromString("assistant"));
        assertEquals(MessageRole.ASSISTANT, MessageRole.fromString("model"));
        assertEquals(MessageRole.ASSISTANT, MessageRole.fromString(null));
    }
}
