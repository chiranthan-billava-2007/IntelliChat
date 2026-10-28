package com.intellichat.model;

/**
 * Defines the response formatting and verbosity style requested by the user.
 */
public enum ResponseStyle {
    SIMPLE(
            "Simple & Concise",
            "Direct, concise answers without fluff",
            "You are a helpful, accurate, and concise AI assistant. Provide direct, succinct, "
                    + "and easy-to-understand responses. Avoid lengthy filler, preamble, or repetition. "
                    + "Get straight to the point."
    ),
    DETAILED(
            "Detailed & In-Depth",
            "Comprehensive answers with explanations & examples",
            "You are a knowledgeable, thorough, and articulate AI assistant. Provide comprehensive, "
                    + "well-structured, and in-depth responses. Include relevant explanations, step-by-step "
                    + "breakdowns, practical examples, and formatted sections/code blocks where appropriate."
    );

    private final String displayName;
    private final String description;
    private final String systemInstruction;

    ResponseStyle(String displayName, String description, String systemInstruction) {
        this.displayName = displayName;
        this.description = description;
        this.systemInstruction = systemInstruction;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public String getSystemInstruction() {
        return systemInstruction;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
