package com.intellichat.manager;

import com.intellichat.model.ChatMessage;
import com.intellichat.model.ChatSession;
import com.intellichat.model.ResponseStyle;
import com.intellichat.service.AIException;
import com.intellichat.service.AIProviderConfig;
import com.intellichat.service.AIService;
import com.intellichat.service.MockAIService;
import com.intellichat.storage.ChatHistoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ChatManager Coordination Tests")
class ChatManagerTest {

    @TempDir
    Path tempStorageDir;

    private ChatHistoryService storageService;
    private MockAIService mockAIService;
    private ChatManager chatManager;

    @BeforeEach
    void setUp() {
        storageService = new ChatHistoryService(tempStorageDir);
        mockAIService = new MockAIService();
        chatManager = new ChatManager(storageService, mockAIService);
    }

    @AfterEach
    void tearDown() {
        chatManager.shutdown();
    }

    @Test
    @DisplayName("Creates initial conversation on startup")
    void testInitialSessionCreation() {
        ChatSession current = chatManager.getCurrentSession();
        assertNotNull(current);
        assertEquals(1, chatManager.getAllSessions().size());
    }

    @Test
    @DisplayName("Creates new session and adds it to the front of the list")
    void testCreateNewSession() {
        ChatSession initial = chatManager.getCurrentSession();
        ChatSession created = chatManager.createNewSession();

        assertNotEquals(initial.getId(), created.getId());
        assertEquals(created.getId(), chatManager.getCurrentSession().getId());
        assertEquals(2, chatManager.getAllSessions().size());
        assertEquals(created, chatManager.getAllSessions().get(0));
    }

    @Test
    @DisplayName("Sends message asynchronously, triggers listener callbacks, and stores response")
    void testSendMessageAsynchronously() throws Exception {
        CountDownLatch messageLatch = new CountDownLatch(2); // 1 for user msg, 1 for AI msg
        CountDownLatch generationLatch = new CountDownLatch(2); // 1 for start, 1 for end
        AtomicBoolean errorReported = new AtomicBoolean(false);

        chatManager.addListener(new ChatEventListener() {
            @Override
            public void onSessionSelected(ChatSession session) {}

            @Override
            public void onSessionsListChanged(java.util.List<ChatSession> allSessions) {}

            @Override
            public void onMessageAdded(ChatSession session, ChatMessage message) {
                messageLatch.countDown();
            }

            @Override
            public void onGenerationStateChanged(boolean isGenerating) {
                generationLatch.countDown();
            }

            @Override
            public void onError(String title, String message, String tip) {
                errorReported.set(true);
            }

            @Override
            public void onProviderChanged(com.intellichat.service.AIService newService) {}
        });

        ChatMessage reply = chatManager.sendMessage("Hi there!", ResponseStyle.SIMPLE)
                .get(5, TimeUnit.SECONDS);

        assertNotNull(reply);
        assertTrue(reply.isAssistant());
        assertEquals(2, chatManager.getCurrentSession().getMessageCount());
        assertFalse(errorReported.get());

        assertTrue(messageLatch.await(5, TimeUnit.SECONDS));
        assertTrue(generationLatch.await(5, TimeUnit.SECONDS));
    }

    @Test
    @DisplayName("Empty message triggers error and returns failed future")
    void testEmptyMessageValidation() {
        AtomicBoolean errorFired = new AtomicBoolean(false);
        chatManager.addListener(new ChatEventListener() {
            @Override public void onSessionSelected(ChatSession s) {}
            @Override public void onSessionsListChanged(java.util.List<ChatSession> l) {}
            @Override public void onMessageAdded(ChatSession s, ChatMessage m) {}
            @Override public void onGenerationStateChanged(boolean g) {}
            @Override public void onError(String t, String m, String tip) { errorFired.set(true); }
            @Override public void onProviderChanged(com.intellichat.service.AIService n) {}
        });

        assertThrows(Exception.class, () -> {
            chatManager.sendMessage("   ", ResponseStyle.SIMPLE).join();
        });
        assertTrue(errorFired.get());
    }

    @Test
    @DisplayName("Clears current conversation successfully")
    void testClearCurrentConversation() throws Exception {
        chatManager.sendMessage("Hello", ResponseStyle.SIMPLE).get(5, TimeUnit.SECONDS);
        assertEquals(2, chatManager.getCurrentSession().getMessageCount());

        chatManager.clearCurrentConversation();
        assertEquals(0, chatManager.getCurrentSession().getMessageCount());
    }

    @Test
    @DisplayName("Persists AI reply to its own session when user switches sessions mid-generation")
    void testReplyPersistedAfterSessionSwitch() throws Exception {
        CountDownLatch generationStarted = new CountDownLatch(1);
        CountDownLatch releaseReply = new CountDownLatch(1);
        AIService blockingService = new AIService() {
            @Override
            public String generateResponse(List<ChatMessage> history, ResponseStyle style) throws AIException {
                generationStarted.countDown();
                try {
                    if (!releaseReply.await(5, TimeUnit.SECONDS)) {
                        throw new AIException(AIException.ErrorType.NETWORK_ERROR, "Test timed out");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AIException(AIException.ErrorType.NETWORK_ERROR, "Interrupted", e);
                }
                return "Delayed reply";
            }
            @Override public String getProviderName() { return "Blocking Test Service"; }
            @Override public AIProviderConfig getConfig() { return AIProviderConfig.mock(); }
            @Override public void testConnection() {}
            @Override public boolean isConfigured() { return true; }
        };

        chatManager.shutdown();
        chatManager = new ChatManager(storageService, blockingService);
        ChatSession originalSession = chatManager.getCurrentSession();

        CompletableFuture<ChatMessage> future = chatManager.sendMessage("Question", ResponseStyle.SIMPLE);
        assertTrue(generationStarted.await(5, TimeUnit.SECONDS));

        // User switches to a different conversation while the reply is still generating
        ChatSession otherSession = chatManager.createNewSession();
        assertNotEquals(originalSession.getId(), otherSession.getId());

        releaseReply.countDown();
        future.get(5, TimeUnit.SECONDS);

        ChatSession persisted = storageService.loadSession(originalSession.getId()).orElseThrow();
        assertEquals(2, persisted.getMessageCount());
        assertEquals("Delayed reply", persisted.getLastMessage().getContent());
    }
}
