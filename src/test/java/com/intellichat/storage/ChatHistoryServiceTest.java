package com.intellichat.storage;

import com.intellichat.model.ChatMessage;
import com.intellichat.model.ChatSession;
import com.intellichat.model.ResponseStyle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ChatHistoryService Persistence Tests")
class ChatHistoryServiceTest {

    @TempDir
    Path tempStorageDir;

    private ChatHistoryService storageService;

    @BeforeEach
    void setUp() {
        storageService = new ChatHistoryService(tempStorageDir);
    }

    @Test
    @DisplayName("Saves and reloads a single chat session successfully")
    void testSaveAndLoadSession() throws StorageException {
        ChatSession session = new ChatSession("Algorithms & Data Structures");
        session.addMessage(ChatMessage.user("What is the time complexity of QuickSort?"));
        session.addMessage(ChatMessage.assistant("Average O(N log N), worst case O(N^2).", ResponseStyle.SIMPLE));

        storageService.saveSession(session);

        assertTrue(storageService.sessionExists(session.getId()));

        Optional<ChatSession> loaded = storageService.loadSession(session.getId());
        assertTrue(loaded.isPresent());
        assertEquals(session.getId(), loaded.get().getId());
        assertEquals("Algorithms & Data Structures", loaded.get().getTitle());
        assertEquals(2, loaded.get().getMessageCount());
    }

    @Test
    @DisplayName("Loads all sessions ordered by most recent update")
    void testLoadAllSessionsOrdered() throws Exception {
        ChatSession s1 = new ChatSession("First Topic");
        s1.addMessage(ChatMessage.user("Msg 1"));
        storageService.saveSession(s1);

        Thread.sleep(50); // Ensure timestamp difference

        ChatSession s2 = new ChatSession("Second Topic");
        s2.addMessage(ChatMessage.user("Msg 2"));
        storageService.saveSession(s2);

        List<ChatSession> all = storageService.loadAllSessions();
        assertEquals(2, all.size());
        // Most recent should be first
        assertEquals(s2.getId(), all.get(0).getId());
        assertEquals(s1.getId(), all.get(1).getId());
    }

    @Test
    @DisplayName("Deletes a session and removes file from disk")
    void testDeleteSession() throws StorageException {
        ChatSession session = new ChatSession("To be deleted");
        storageService.saveSession(session);
        assertTrue(storageService.sessionExists(session.getId()));

        storageService.deleteSession(session.getId());
        assertFalse(storageService.sessionExists(session.getId()));
        assertTrue(storageService.loadSession(session.getId()).isEmpty());
    }

    @Test
    @DisplayName("Clears all sessions completely")
    void testClearAll() throws StorageException {
        storageService.saveSession(new ChatSession("Chat 1"));
        storageService.saveSession(new ChatSession("Chat 2"));
        storageService.saveSession(new ChatSession("Chat 3"));

        assertEquals(3, storageService.loadAllSessions().size());

        storageService.clearAll();
        assertEquals(0, storageService.loadAllSessions().size());
    }
}
