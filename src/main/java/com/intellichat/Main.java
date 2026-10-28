package com.intellichat;

import com.formdev.flatlaf.FlatDarkLaf;
import com.intellichat.manager.ChatManager;
import com.intellichat.model.ChatMessage;
import com.intellichat.model.ChatSession;
import com.intellichat.model.ResponseStyle;
import com.intellichat.service.AIProviderConfig;
import com.intellichat.service.AIService;
import com.intellichat.service.LLMApiService;
import com.intellichat.service.MockAIService;
import com.intellichat.storage.ChatHistoryService;
import com.intellichat.storage.ChatStorage;
import com.intellichat.ui.ChatWindow;

import javax.swing.*;
import java.awt.*;
import java.util.Scanner;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Main application entry point for IntelliChat.
 * Orchestrates service initialization, Look and Feel setup, and thread-safe UI creation.
 */
public class Main {

    private static final Logger LOGGER = Logger.getLogger(Main.class.getName());

    public static void main(String[] args) {
        boolean forceCli = false;
        for (String arg : args) {
            if ("--cli".equalsIgnoreCase(arg) || "-c".equalsIgnoreCase(arg)) {
                forceCli = true;
                break;
            }
        }

        // 1. Initialize Persistence Layer
        ChatStorage storage = new ChatHistoryService();

        // 2. Initialize AI Service (Auto-detect environment or default to Mock)
        AIService aiService = createConfiguredAIService();

        // 3. Initialize Central Chat Manager
        ChatManager chatManager = new ChatManager(storage, aiService);

        // 4. Launch GUI or CLI depending on environment and arguments
        boolean isHeadless = GraphicsEnvironment.isHeadless();
        if (forceCli || isHeadless) {
            LOGGER.info("Starting IntelliChat in CLI Mode (Headless: " + isHeadless + ", ForceCLI: " + forceCli + ")...");
            runCliMode(chatManager);
        } else {
            launchSwingGui(chatManager);
        }
    }

    /**
     * Initializes the AI service by inspecting environment variables.
     * Prefers Groq or Gemini free-tier endpoints, falling back to MockAIService if no keys are present.
     */
    private static AIService createConfiguredAIService() {
        AIProviderConfig envConfig = AIProviderConfig.fromEnvironment();
        if (envConfig.isMock()) {
            LOGGER.info("No LLM API keys detected in environment. Using MockAIService for offline evaluation.");
            return new MockAIService(envConfig);
        } else {
            LOGGER.info("Configured AI Provider from environment: " + envConfig.getProviderType().getDisplayName());
            return new LLMApiService(envConfig);
        }
    }

    /**
     * Configures FlatLaf Look & Feel and launches the Swing GUI on the Event Dispatch Thread (EDT).
     */
    private static void launchSwingGui(ChatManager chatManager) {
        try {
            // Install modern FlatDarkLaf theme
            FlatDarkLaf.setup();
            UIManager.put("Button.arc", 8);
            UIManager.put("Component.arc", 8);
            UIManager.put("TextComponent.arc", 6);
            UIManager.put("ScrollBar.showButtons", false);
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Failed to apply FlatLaf theme, using system default.", ex);
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
        }

        // Thread-safe dispatch to Swing Event Dispatch Thread (EDT)
        SwingUtilities.invokeLater(() -> {
            try {
                ChatWindow window = new ChatWindow(chatManager);
                window.setVisible(true);
            } catch (Exception ex) {
                LOGGER.log(Level.SEVERE, "Failed to initialize ChatWindow", ex);
                System.err.println("Fatal error starting IntelliChat UI: " + ex.getMessage());
                ex.printStackTrace();
            }
        });
    }

    /**
     * Fallback terminal/CLI mode for headless execution, automated testing, or terminal lovers.
     */
    private static void runCliMode(ChatManager chatManager) {
        System.out.println("=================================================");
        System.out.println("       🤖 IntelliChat — AI Assistant (CLI)       ");
        System.out.println("=================================================");
        System.out.println("Provider: " + chatManager.getAiService().getProviderName());
        System.out.println("Commands:");
        System.out.println("  'exit'          - Quit application");
        System.out.println("  'new'           - Start a new conversation");
        System.out.println("  'style'         - Toggle Simple / Detailed mode");
        System.out.println("  'history'       - View current conversation");
        System.out.println("=================================================\n");

        Scanner scanner = new Scanner(System.in);
        ResponseStyle currentStyle = ResponseStyle.DETAILED;

        while (true) {
            System.out.print("[" + currentStyle.name() + "] You: ");
            if (!scanner.hasNextLine()) break;
            String input = scanner.nextLine().trim();

            if (input.equalsIgnoreCase("exit")) {
                System.out.println("IntelliChat: Goodbye!");
                break;
            }

            if (input.equalsIgnoreCase("new")) {
                chatManager.createNewSession();
                System.out.println("IntelliChat: Started a new conversation.");
                continue;
            }

            if (input.equalsIgnoreCase("style")) {
                currentStyle = (currentStyle == ResponseStyle.DETAILED) ? ResponseStyle.SIMPLE : ResponseStyle.DETAILED;
                System.out.println("IntelliChat: Switched style to " + currentStyle.getDisplayName());
                continue;
            }

            if (input.equalsIgnoreCase("history")) {
                ChatSession current = chatManager.getCurrentSession();
                System.out.println("--- Conversation History (" + current.getTitle() + ") ---");
                for (ChatMessage m : current.getMessages()) {
                    System.out.printf("[%s] %s: %s%n", m.getRole().getDisplayName(), m.getTimestamp(), m.getContent());
                }
                System.out.println("-------------------------------------------------");
                continue;
            }

            if (input.isBlank()) {
                System.out.println("IntelliChat: Please enter a message.");
                continue;
            }

            System.out.print("IntelliChat: (thinking...) \r");
            try {
                ChatMessage reply = chatManager.sendMessage(input, currentStyle).join();
                System.out.println("IntelliChat: " + reply.getContent() + "\n");
            } catch (Exception ex) {
                Throwable cause = (ex.getCause() != null) ? ex.getCause() : ex;
                System.out.println("IntelliChat Error: " + cause.getMessage() + "\n");
            }
        }

        scanner.close();
        chatManager.shutdown();
    }
}
