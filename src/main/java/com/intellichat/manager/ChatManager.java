package com.intellichat.manager;

import com.intellichat.model.ChatMessage;
import com.intellichat.model.ChatSession;
import com.intellichat.model.ResponseStyle;
import com.intellichat.service.AIException;
import com.intellichat.service.AIProviderConfig;
import com.intellichat.service.AIService;
import com.intellichat.service.LLMApiService;
import com.intellichat.service.MockAIService;
import com.intellichat.storage.ChatStorage;
import com.intellichat.storage.StorageException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Central coordinator and business logic manager for IntelliChat.
 * Demonstrates MVC architecture, concurrency management, Observer pattern,
 * collections manipulation, and decoupled service orchestration.
 */
public class ChatManager {

    private static final Logger LOGGER = Logger.getLogger(ChatManager.class.getName());

    private final ChatStorage storageService;
    private final List<ChatSession> sessions = new ArrayList<>();
    private ChatSession currentSession;
    private AIService aiService;

    private final List<ChatEventListener> listeners = new CopyOnWriteArrayList<>();
    private final ExecutorService backgroundExecutor = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "IntelliChat-Worker");
        t.setDaemon(true);
        return t;
    });

    private volatile boolean isGenerating = false;

    public ChatManager(ChatStorage storageService, AIService initialAiService) {
        this.storageService = Objects.requireNonNull(storageService, "Storage service must not be null");
        this.aiService = (initialAiService != null) ? initialAiService : createDefaultService();
        initializeSessions();
    }

    private static AIService createDefaultService() {
        AIProviderConfig config = AIProviderConfig.fromEnvironment();
        if (config.isMock()) {
            LOGGER.info("No external LLM API key detected in environment. Initializing MockAIService.");
            return new MockAIService(config);
        } else {
            LOGGER.info("Detected API key for provider: " + config.getProviderType());
            return new LLMApiService(config);
        }
    }

    private synchronized void initializeSessions() {
        try {
            List<ChatSession> loaded = storageService.loadAllSessions();
            sessions.clear();
            sessions.addAll(loaded);
        } catch (StorageException e) {
            LOGGER.log(Level.WARNING, "Failed to load prior chat history", e);
        }

        if (sessions.isEmpty()) {
            ChatSession initial = new ChatSession("Welcome to IntelliChat");
            sessions.add(initial);
            currentSession = initial;
            saveCurrentSessionSilently();
        } else {
            currentSession = sessions.get(0);
        }
    }

    public synchronized ChatSession getCurrentSession() {
        return currentSession;
    }

    public synchronized List<ChatSession> getAllSessions() {
        return Collections.unmodifiableList(new ArrayList<>(sessions));
    }

    public synchronized ChatSession createNewSession() {
        ChatSession newSession = new ChatSession();
        sessions.add(0, newSession);
        currentSession = newSession;
        saveCurrentSessionSilently();

        fireSessionSelected(newSession);
        fireSessionsListChanged();
        return newSession;
    }

    public synchronized void selectSession(String sessionId) {
        if (sessionId == null) return;
        Optional<ChatSession> match = sessions.stream()
                .filter(s -> s.getId().equals(sessionId))
                .findFirst();

        if (match.isPresent()) {
            currentSession = match.get();
            fireSessionSelected(currentSession);
        }
    }

    public synchronized void clearCurrentConversation() {
        if (currentSession != null) {
            currentSession.clearMessages();
            saveCurrentSessionSilently();
            fireSessionSelected(currentSession);
        }
    }

    public synchronized void deleteSession(String sessionId) {
        if (sessionId == null) return;
        Optional<ChatSession> match = sessions.stream()
                .filter(s -> s.getId().equals(sessionId))
                .findFirst();

        if (match.isPresent()) {
            ChatSession toRemove = match.get();
            sessions.remove(toRemove);

            try {
                storageService.deleteSession(sessionId);
            } catch (StorageException e) {
                LOGGER.log(Level.WARNING, "Failed to delete session file", e);
            }

            if (sessions.isEmpty()) {
                createNewSession();
            } else if (currentSession.getId().equals(sessionId)) {
                currentSession = sessions.get(0);
                fireSessionSelected(currentSession);
            }

            fireSessionsListChanged();
        }
    }

    public synchronized void renameSession(String sessionId, String newTitle) {
        if (sessionId == null || newTitle == null || newTitle.isBlank()) return;
        sessions.stream()
                .filter(s -> s.getId().equals(sessionId))
                .findFirst()
                .ifPresent(s -> {
                    s.setTitle(newTitle);
                    try {
                        storageService.saveSession(s);
                    } catch (StorageException e) {
                        LOGGER.log(Level.WARNING, "Failed to persist renamed session", e);
                    }
                    fireSessionsListChanged();
                });
    }

    /**
     * Sends a message to the active AI service and handles response asynchronously.
     * Guaranteed not to block the caller.
     */
    public CompletableFuture<ChatMessage> sendMessage(String text, ResponseStyle style) {
        if (text == null || text.isBlank()) {
            CompletableFuture<ChatMessage> failed = new CompletableFuture<>();
            failed.completeExceptionally(new AIException(AIException.ErrorType.EMPTY_INPUT, "Please enter a message before sending."));
            fireError("Empty Message", "Cannot send empty text.", "Type a message in the text box below.");
            return failed;
        }

        if (isGenerating) {
            CompletableFuture<ChatMessage> failed = new CompletableFuture<>();
            failed.completeExceptionally(new IllegalStateException("AI is currently generating a response. Please wait."));
            return failed;
        }

        final ChatSession targetSession = currentSession;
        final ChatMessage userMsg = ChatMessage.user(text.trim());
        targetSession.addMessage(userMsg);
        saveSessionSilently(targetSession);

        fireMessageAdded(targetSession, userMsg);
        fireSessionsListChanged();
        setGenerating(true);

        CompletableFuture<ChatMessage> future = new CompletableFuture<>();

        backgroundExecutor.submit(() -> {
            try {
                List<ChatMessage> historyCopy = targetSession.getMessages();
                String replyContent = aiService.generateResponse(historyCopy, style);

                ChatMessage aiMsg = ChatMessage.assistant(replyContent, style);
                synchronized (ChatManager.this) {
                    targetSession.addMessage(aiMsg);
                    // Persist the session that received the reply, even if the user
                    // switched to a different conversation while it was generating.
                    saveSessionSilently(targetSession);
                }

                fireMessageAdded(targetSession, aiMsg);
                fireSessionsListChanged();
                future.complete(aiMsg);
            } catch (AIException ex) {
                LOGGER.log(Level.WARNING, "AI generation failed: " + ex.getMessage(), ex);
                fireError(
                        "AI Error (" + ex.getErrorType() + ")",
                        ex.getMessage(),
                        ex.getTroubleshootingTip()
                );
                future.completeExceptionally(ex);
            } catch (Exception ex) {
                LOGGER.log(Level.SEVERE, "Unexpected error in ChatManager worker", ex);
                fireError("Unexpected Error", ex.getMessage(), "Check application logs for details.");
                future.completeExceptionally(ex);
            } finally {
                setGenerating(false);
            }
        });

        return future;
    }

    public synchronized void setAIProvider(AIProviderConfig config) {
        Objects.requireNonNull(config, "Config must not be null");
        if (config.isMock()) {
            this.aiService = new MockAIService(config);
        } else {
            this.aiService = new LLMApiService(config);
        }
        fireProviderChanged(this.aiService);
    }

    public synchronized AIService getAiService() {
        return aiService;
    }

    public boolean isGenerating() {
        return isGenerating;
    }

    private void setGenerating(boolean generating) {
        this.isGenerating = generating;
        for (ChatEventListener listener : listeners) {
            try {
                listener.onGenerationStateChanged(generating);
            } catch (Exception e) {
                LOGGER.log(Level.WARNING, "Error notifying listener", e);
            }
        }
    }

    private synchronized void saveCurrentSessionSilently() {
        saveSessionSilently(currentSession);
    }

    private synchronized void saveSessionSilently(ChatSession session) {
        if (session != null) {
            try {
                storageService.saveSession(session);
            } catch (StorageException e) {
                LOGGER.log(Level.WARNING, "Failed to auto-save session: " + session.getId(), e);
            }
        }
    }

    // Observer methods
    public void addListener(ChatEventListener listener) {
        if (listener != null) listeners.add(listener);
    }

    public void removeListener(ChatEventListener listener) {
        listeners.remove(listener);
    }

    private void fireSessionSelected(ChatSession session) {
        for (ChatEventListener l : listeners) {
            try { l.onSessionSelected(session); } catch (Exception ignored) {}
        }
    }

    private void fireSessionsListChanged() {
        List<ChatSession> copy = getAllSessions();
        for (ChatEventListener l : listeners) {
            try { l.onSessionsListChanged(copy); } catch (Exception ignored) {}
        }
    }

    private void fireMessageAdded(ChatSession session, ChatMessage msg) {
        for (ChatEventListener l : listeners) {
            try { l.onMessageAdded(session, msg); } catch (Exception ignored) {}
        }
    }

    private void fireError(String title, String message, String tip) {
        for (ChatEventListener l : listeners) {
            try { l.onError(title, message, tip); } catch (Exception ignored) {}
        }
    }

    private void fireProviderChanged(AIService service) {
        for (ChatEventListener l : listeners) {
            try { l.onProviderChanged(service); } catch (Exception ignored) {}
        }
    }

    public void shutdown() {
        backgroundExecutor.shutdownNow();
    }
}
