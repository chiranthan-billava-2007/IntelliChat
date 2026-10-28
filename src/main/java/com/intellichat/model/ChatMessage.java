package com.intellichat.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents an individual chat message in a conversation.
 * Demonstrates encapsulation, immutability, constructors, and Jackson serialization.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public final class ChatMessage {

    private final String id;
    private final MessageRole role;
    private final String content;
    private final Instant timestamp;
    private final ResponseStyle style;

    /**
     * Full constructor for Jackson deserialization and internal initialization.
     */
    @JsonCreator
    public ChatMessage(
            @JsonProperty("id") String id,
            @JsonProperty("role") MessageRole role,
            @JsonProperty("content") String content,
            @JsonProperty("timestamp") Instant timestamp,
            @JsonProperty("style") ResponseStyle style
    ) {
        this.id = (id != null && !id.isBlank()) ? id : UUID.randomUUID().toString();
        this.role = Objects.requireNonNull(role, "MessageRole must not be null");
        this.content = (content != null) ? content.trim() : "";
        this.timestamp = (timestamp != null) ? timestamp : Instant.now();
        this.style = style;
    }

    /**
     * Factory method for creating a user message.
     */
    public static ChatMessage user(String content) {
        return new ChatMessage(UUID.randomUUID().toString(), MessageRole.USER, content, Instant.now(), null);
    }

    /**
     * Factory method for creating an assistant message with a specified style.
     */
    public static ChatMessage assistant(String content, ResponseStyle style) {
        return new ChatMessage(UUID.randomUUID().toString(), MessageRole.ASSISTANT, content, Instant.now(), style);
    }

    /**
     * Factory method for creating a system message.
     */
    public static ChatMessage system(String content) {
        return new ChatMessage(UUID.randomUUID().toString(), MessageRole.SYSTEM, content, Instant.now(), null);
    }

    public String getId() {
        return id;
    }

    public MessageRole getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public ResponseStyle getStyle() {
        return style;
    }

    public boolean isUser() {
        return role == MessageRole.USER;
    }

    public boolean isAssistant() {
        return role == MessageRole.ASSISTANT;
    }

    public boolean isSystem() {
        return role == MessageRole.SYSTEM;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ChatMessage that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return String.format("[%s] %s (%s): %s",
                timestamp, role.getDisplayName(), (style != null ? style.name() : "N/A"),
                (content.length() > 30 ? content.substring(0, 27) + "..." : content));
    }
}
