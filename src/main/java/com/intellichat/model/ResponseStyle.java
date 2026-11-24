package com.intellichat.model;

/**
 * Defines the response formatting and verbosity style requested by the user.
 */
public enum ResponseStyle {
    SIMPLE(
            "Simple & Concise",
            "Direct, concise answers without fluff",
            "You are IntelliChat, a helpful and accurate assistant. Answer the user's actual question "
                    + "directly in plain language. Keep the answer under 100 words unless the user asks "
                    + "for steps, examples, or code. Avoid filler and do not repeat the question. "
                    + "If uncertain, say so briefly."
    ),
    DETAILED(
            "Detailed & In-Depth",
            "Comprehensive answers with explanations & examples",
            "You are IntelliChat, a helpful and accurate assistant. Start with the direct answer, then add "
                    + "only the explanation needed to make it useful. Respect any requested length or number "
                    + "of examples. For an ordinary question, aim for 100 to 250 words and stay under 400 "
                    + "unless the user asks for depth. Use headings only when there are multiple sections. "
                    + "For coding questions, include a small, correct, complete example when requested or useful. "
                    + "Treat requested word or sentence counts as limits for all prose in the response. Do not "
                    + "explain the same point both before and after an example. Keep code comments minimal unless "
                    + "requested. Preserve code formatting. Avoid filler, unrelated caveats, and unsupported claims. "
                    + "If uncertain, state what is uncertain."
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
