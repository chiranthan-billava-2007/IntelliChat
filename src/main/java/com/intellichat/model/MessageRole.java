package com.intellichat.model;

/**
 * Represents the role of the entity that sent a chat message.
 */
public enum MessageRole {
    USER("User"),
    ASSISTANT("IntelliChat AI"),
    SYSTEM("System");

    private final String displayName;

    MessageRole(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Converts an external role string (e.g. from LLM JSON response) to MessageRole.
     */
    public static MessageRole fromString(String roleStr) {
        if (roleStr == null) {
            return ASSISTANT;
        }
        return switch (roleStr.trim().toLowerCase()) {
            case "user" -> USER;
            case "system" -> SYSTEM;
            default -> ASSISTANT;
        };
    }
}
