package com.intellichat.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ChatSession Model Tests")
class ChatSessionTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("ChatSession initializes with default title and empty message list")
    void testInitialization() {
        ChatSession session = new ChatSession();
        assertNotNull(session.getId());
        assertEquals("New Conversation", session.getTitle());
        assertTrue(session.isEmpty());
        assertEquals(0, session.getMessageCount());
        assertNull(session.getLastMessage());
    }

    @Test
    @DisplayName("Adding messages updates count and auto-titles from first user message")
    void testAddMessageAndAutoTitle() {
        ChatSession session = new ChatSession();
        ChatMessage userMsg = ChatMessage.user("Explain polymorphism in Java with an example");
        session.addMessage(userMsg);

        assertEquals(1, session.getMessageCount());
        assertFalse(session.isEmpty());
        assertEquals(userMsg, session.getLastMessage());
        assertTrue(session.getTitle().startsWith("Explain polymorphism in Java"));

        ChatMessage aiMsg = ChatMessage.assistant("Polymorphism allows...", ResponseStyle.SIMPLE);
        session.addMessage(aiMsg);
        assertEquals(2, session.getMessageCount());
        assertEquals(aiMsg, session.getLastMessage());
    }

    @Test
    @DisplayName("getMessages returns unmodifiable list preserving encapsulation")
    void testEncapsulationPreserved() {
        ChatSession session = new ChatSession();
        session.addMessage(ChatMessage.user("Test"));

        assertThrows(UnsupportedOperationException.class, () -> {
            session.getMessages().add(ChatMessage.user("Hacked"));
        });
    }

    @Test
    @DisplayName("clearMessages removes all messages and updates timestamp")
    void testClearMessages() {
        ChatSession session = new ChatSession("Math Discussion");
        session.addMessage(ChatMessage.user("What is 2 + 2?"));
        session.addMessage(ChatMessage.assistant("4", ResponseStyle.SIMPLE));
        assertEquals(2, session.getMessageCount());

        session.clearMessages();
        assertEquals(0, session.getMessageCount());
        assertTrue(session.isEmpty());
        assertEquals("Math Discussion", session.getTitle());
    }

    @Test
    @DisplayName("ChatSession serialization round-trip with Jackson")
    void testJsonRoundTrip() throws Exception {
        ChatSession session = new ChatSession("Coding Session");
        session.addMessage(ChatMessage.user("Write hello world in Java"));
        session.addMessage(ChatMessage.assistant("System.out.println(\"Hello\");", ResponseStyle.SIMPLE));

        String json = objectMapper.writeValueAsString(session);
        assertNotNull(json);

        ChatSession loaded = objectMapper.readValue(json, ChatSession.class);
        assertEquals(session.getId(), loaded.getId());
        assertEquals(session.getTitle(), loaded.getTitle());
        assertEquals(2, loaded.getMessageCount());
        assertEquals("Write hello world in Java", loaded.getMessages().get(0).getContent());
    }
}
