package com.intellichat.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a chat conversation session containing a sequence of messages.
 * Demonstrates encapsulation, defensive copying, collections, and persistence support.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChatSession {

    private final String id;
    private String title;
    private final Instant createdAt;
    private Instant updatedAt;
    private final List<ChatMessage> messages;

    /**
     * Default constructor for Jackson and new session creation.
     */
    @JsonCreator
    public ChatSession(
            @JsonProperty("id") String id,
            @JsonProperty("title") String title,
            @JsonProperty("createdAt") Instant createdAt,
            @JsonProperty("updatedAt") Instant updatedAt,
            @JsonProperty("messages") List<ChatMessage> messages
    ) {
        this.id = (id != null && !id.isBlank()) ? id : UUID.randomUUID().toString();
        this.title = (title != null && !title.isBlank()) ? title.trim() : "New Conversation";
        this.createdAt = (createdAt != null) ? createdAt : Instant.now();
        this.updatedAt = (updatedAt != null) ? updatedAt : this.createdAt;
        this.messages = (messages != null) ? new ArrayList<>(messages) : new ArrayList<>();
    }

    /**
     * Convenience constructor for creating a new session with an initial title.
     */
    public ChatSession(String title) {
        this(UUID.randomUUID().toString(), title, Instant.now(), Instant.now(), new ArrayList<>());
    }

    /**
     * Convenience constructor with default title.
     */
    public ChatSession() {
        this("New Conversation");
    }

    public String getId() {
        return id;
    }

    public synchronized String getTitle() {
        return title;
    }

    public synchronized void setTitle(String title) {
        if (title != null && !title.isBlank()) {
            this.title = title.trim();
            this.updatedAt = Instant.now();
        }
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public synchronized Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Returns an unmodifiable view of messages to preserve encapsulation.
     */
    public synchronized List<ChatMessage> getMessages() {
        return Collections.unmodifiableList(new ArrayList<>(messages));
    }

    /**
     * Appends a message to the session and updates the timestamp.
     */
    public synchronized void addMessage(ChatMessage message) {
        Objects.requireNonNull(message, "Message must not be null");
        messages.add(message);
        this.updatedAt = Instant.now();

        // Auto-title on first user message if title is still default
        if (messages.size() <= 2 && "New Conversation".equalsIgnoreCase(title) && message.isUser()) {
            autoGenerateTitle(message.getContent());
        }
    }

    /**
     * Clears all messages in the session.
     */
    public synchronized void clearMessages() {
        messages.clear();
        this.updatedAt = Instant.now();
    }

    /**
     * Auto-generates a clean title from the user's initial prompt.
     */
    public synchronized void autoGenerateTitle(String prompt) {
        if (prompt == null || prompt.isBlank()) {
            return;
        }
        String clean = prompt.replaceAll("\\s+", " ").trim();
        if (clean.length() > 36) {
            this.title = clean.substring(0, 33) + "...";
        } else {
            this.title = clean;
        }
    }

    @JsonIgnore
    public synchronized boolean isEmpty() {
        return messages.isEmpty();
    }

    @JsonIgnore
    public synchronized int getMessageCount() {
        return messages.size();
    }

    @JsonIgnore
    public synchronized ChatMessage getLastMessage() {
        if (messages.isEmpty()) {
            return null;
        }
        return messages.get(messages.size() - 1);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ChatSession that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return title + " (" + messages.size() + " messages)";
    }
}
