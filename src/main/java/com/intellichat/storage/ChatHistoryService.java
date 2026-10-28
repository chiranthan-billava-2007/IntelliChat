package com.intellichat.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.intellichat.model.ChatSession;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Concrete persistence service managing local JSON files for chat history.
 * Demonstrates Java NIO, Jackson ObjectMapper, atomic file operations, and exception handling.
 */
public class ChatHistoryService implements ChatStorage {

    private static final Logger LOGGER = Logger.getLogger(ChatHistoryService.class.getName());
    private static final String DEFAULT_STORAGE_DIR = "chat_history";
    private static final String JSON_EXTENSION = ".json";

    private final Path storageDirectory;
    private final ObjectMapper objectMapper;

    /**
     * Constructs the service with the specified storage directory path.
     */
    public ChatHistoryService(Path storageDirectory) {
        this.storageDirectory = storageDirectory.toAbsolutePath().normalize();
        this.objectMapper = createConfiguredMapper();
        ensureDirectoryExists();
    }

    /**
     * Convenience constructor using standard local folder.
     */
    public ChatHistoryService() {
        this(Paths.get(System.getProperty("user.dir"), DEFAULT_STORAGE_DIR));
    }

    private ObjectMapper createConfiguredMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    private void ensureDirectoryExists() {
        try {
            if (!Files.exists(storageDirectory)) {
                Files.createDirectories(storageDirectory);
                LOGGER.info("Created chat history directory: " + storageDirectory);
            }
        } catch (IOException e) {
            LOGGER.log(Level.SEVERE, "Failed to create chat storage directory: " + storageDirectory, e);
        }
    }

    private Path getSessionFilePath(String sessionId) {
        // Sanitize sessionId to avoid path traversal
        String safeName = sessionId.replaceAll("[^a-zA-Z0-9_-]", "") + JSON_EXTENSION;
        return storageDirectory.resolve(safeName);
    }

    @Override
    public List<ChatSession> loadAllSessions() throws StorageException {
        ensureDirectoryExists();
        List<ChatSession> sessions = new ArrayList<>();

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(storageDirectory, "*" + JSON_EXTENSION)) {
            for (Path entry : stream) {
                try {
                    ChatSession session = objectMapper.readValue(entry.toFile(), ChatSession.class);
                    if (session != null) {
                        sessions.add(session);
                    }
                } catch (Exception ex) {
                    LOGGER.log(Level.WARNING, "Skipping corrupt or unreadable session file: " + entry.getFileName(), ex);
                }
            }
        } catch (IOException e) {
            throw new StorageException("Failed to scan session files in " + storageDirectory, e);
        }

        // Sort descending by updatedAt (most recent conversations first)
        sessions.sort(Comparator.comparing(ChatSession::getUpdatedAt, Comparator.nullsLast(Comparator.naturalOrder())).reversed());
        return sessions;
    }

    @Override
    public Optional<ChatSession> loadSession(String sessionId) throws StorageException {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        Path file = getSessionFilePath(sessionId);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            ChatSession session = objectMapper.readValue(file.toFile(), ChatSession.class);
            return Optional.ofNullable(session);
        } catch (IOException e) {
            throw new StorageException("Failed to load session from file: " + file.getFileName(), e);
        }
    }

    @Override
    public void saveSession(ChatSession session) throws StorageException {
        if (session == null) {
            throw new IllegalArgumentException("Session cannot be null");
        }
        ensureDirectoryExists();
        Path targetFile = getSessionFilePath(session.getId());
        Path tempFile = storageDirectory.resolve(session.getId() + ".tmp");

        try {
            // Write atomically via temporary file to prevent corruption on interruption
            objectMapper.writeValue(tempFile.toFile(), session);
            try {
                Files.move(tempFile, targetFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignored) {}
            throw new StorageException("Failed to save session " + session.getId() + " to disk", e);
        }
    }

    @Override
    public void deleteSession(String sessionId) throws StorageException {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        Path file = getSessionFilePath(sessionId);
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new StorageException("Failed to delete session file: " + file.getFileName(), e);
        }
    }

    @Override
    public void clearAll() throws StorageException {
        ensureDirectoryExists();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(storageDirectory, "*" + JSON_EXTENSION)) {
            for (Path file : stream) {
                Files.deleteIfExists(file);
            }
        } catch (IOException e) {
            throw new StorageException("Failed to clear all chat sessions", e);
        }
    }

    @Override
    public boolean sessionExists(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return false;
        }
        return Files.exists(getSessionFilePath(sessionId));
    }

    public Path getStorageDirectory() {
        return storageDirectory;
    }
}
