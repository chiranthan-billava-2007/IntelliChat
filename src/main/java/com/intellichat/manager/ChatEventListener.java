package com.intellichat.manager;

import com.intellichat.model.ChatMessage;
import com.intellichat.model.ChatSession;
import com.intellichat.service.AIService;

import java.util.List;

/**
 * Listener interface for observing conversation and system state transitions.
 * Implements the Observer pattern to keep UI cleanly decoupled from business logic.
 */
public interface ChatEventListener {

    /**
     * Called when a new session becomes the active conversation.
     */
    void onSessionSelected(ChatSession session);

    /**
     * Called when the list of available conversations changes (added, removed, renamed).
     */
    void onSessionsListChanged(List<ChatSession> allSessions);

    /**
     * Called when a message is added to the active session.
     */
    void onMessageAdded(ChatSession session, ChatMessage message);

    /**
     * Called when message generation begins or ends (for loading indicator / UI blocking).
     */
    void onGenerationStateChanged(boolean isGenerating);

    /**
     * Called when an error occurs that should be communicated to the user.
     */
    void onError(String title, String message, String tip);

    /**
     * Called when the active AI provider or configuration changes.
     */
    void onProviderChanged(AIService newService);
}
