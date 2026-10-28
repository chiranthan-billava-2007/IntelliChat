package com.intellichat.storage;

import com.intellichat.model.ChatSession;

import java.util.List;
import java.util.Optional;

/**
 * Interface abstraction defining the persistence contract for chat conversations.
 * Allows decoupling the storage implementation (e.g. JSON files, database) from the application.
 */
public interface ChatStorage {

    /**
     * Retrieves all saved chat sessions ordered by last update (most recent first).
     */
    List<ChatSession> loadAllSessions() throws StorageException;

    /**
     * Loads a specific chat session by its unique ID.
     */
    Optional<ChatSession> loadSession(String sessionId) throws StorageException;

    /**
     * Persists or updates the specified chat session.
     */
    void saveSession(ChatSession session) throws StorageException;

    /**
     * Deletes a chat session permanently by its unique ID.
     */
    void deleteSession(String sessionId) throws StorageException;

    /**
     * Clears all saved chat sessions.
     */
    void clearAll() throws StorageException;

    /**
     * Checks if a session with the given ID exists.
     */
    boolean sessionExists(String sessionId);
}
