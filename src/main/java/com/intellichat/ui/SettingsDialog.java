package com.intellichat.ui;

import com.intellichat.manager.ChatManager;
import com.intellichat.service.AIException;
import com.intellichat.service.AIProviderConfig;
import com.intellichat.service.ApiKeyVault;
import com.intellichat.service.AIProviderSettingsStore;
import com.intellichat.service.AIService;
import com.intellichat.service.LLMApiService;
import com.intellichat.service.MockAIService;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Settings configuration dialog allowing users to configure API keys,
 * switch providers (Gemini, Groq, OpenAI, Ollama, Mock), and test connectivity.
 * Styled in consistent dark charcoal aesthetic using UITheme.
 */
public class SettingsDialog extends JDialog {

    private static final Logger LOGGER = Logger.getLogger(SettingsDialog.class.getName());

    private final ChatManager chatManager;
    private final JComboBox<AIProviderConfig.ProviderType> providerCombo;
    private final JPasswordField apiKeyField;
    private final JCheckBox showKeyCheck;
    private final JTextField endpointField;
    private final JTextField modelField;
    private final JLabel statusLabel;
    private final JButton testButton;
    private final JButton saveButton;
    private final JButton saveKeyButton;
    private final JButton removeKeyButton;
    private final JLabel keyStatusLabel;
    private final ApiKeyVault apiKeyVault = ApiKeyVault.forCurrentPlatform();

    /** Provider selected before the last change; used to tell default values from user edits. */
    private AIProviderConfig.ProviderType lastProvider;
    /** True while saved/environment values are being pushed into the fields, so listeners do not overwrite them. */
    private boolean loadingConfig;

    public SettingsDialog(JFrame parent, ChatManager chatManager) {
        super(parent, "IntelliChat — AI Provider & API Settings", true);
        this.chatManager = chatManager;

        setSize(580, 620);
        setLocationRelativeTo(parent);
        setResizable(false);
        getContentPane().setBackground(UITheme.BG_WINDOW);
        setLayout(new BorderLayout(12, 12));

        // Form fields
        providerCombo = new JComboBox<>(AIProviderConfig.ProviderType.values());
        providerCombo.setFont(UITheme.FONT_BODY);
        providerCombo.setBackground(UITheme.BG_CARD);
        providerCombo.setForeground(UITheme.TEXT_PRIMARY);

        apiKeyField = new JPasswordField(24);
        apiKeyField.setFont(UITheme.FONT_BODY);
        apiKeyField.setBackground(UITheme.BG_INPUT);
        apiKeyField.setForeground(UITheme.TEXT_PRIMARY);
        apiKeyField.setCaretColor(UITheme.TEXT_PRIMARY);
        apiKeyField.setBorder(new CompoundBorder(
                new LineBorder(UITheme.BORDER_MUTED, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));

        showKeyCheck = new JCheckBox("Show API key");
        showKeyCheck.setFont(UITheme.FONT_SMALL);
        showKeyCheck.setForeground(UITheme.TEXT_SECONDARY);
        showKeyCheck.setOpaque(false);

        endpointField = new JTextField(24);
        endpointField.setFont(UITheme.FONT_BODY);
        endpointField.setBackground(UITheme.BG_INPUT);
        endpointField.setForeground(UITheme.TEXT_PRIMARY);
        endpointField.setCaretColor(UITheme.TEXT_PRIMARY);
        endpointField.setBorder(new CompoundBorder(
                new LineBorder(UITheme.BORDER_MUTED, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));

        modelField = new JTextField(20);
        modelField.setFont(UITheme.FONT_BODY);
        modelField.setBackground(UITheme.BG_INPUT);
        modelField.setForeground(UITheme.TEXT_PRIMARY);
        modelField.setCaretColor(UITheme.TEXT_PRIMARY);
        modelField.setBorder(new CompoundBorder(
                new LineBorder(UITheme.BORDER_MUTED, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));

        statusLabel = new JLabel(" ");
        statusLabel.setFont(UITheme.FONT_SMALL);

        testButton = new JButton("Test Connection");
        UITheme.styleActionButton(testButton, false);

        saveButton = new JButton("Save & Apply");
        UITheme.styleActionButton(saveButton, true);

        saveKeyButton = new JButton("Save Key Securely");
        UITheme.styleGhostButton(saveKeyButton);
        saveKeyButton.setFont(UITheme.FONT_SMALL);
        saveKeyButton.setToolTipText("Stores the key in the system credential store (not in a plaintext file)");

        removeKeyButton = new JButton("Remove Saved Key");
        UITheme.styleGhostButton(removeKeyButton);
        removeKeyButton.setFont(UITheme.FONT_SMALL);

        keyStatusLabel = new JLabel(" ");
        keyStatusLabel.setFont(UITheme.FONT_SMALL);
        keyStatusLabel.setForeground(UITheme.TEXT_SECONDARY);

        initUI();
        loadCurrentConfig();
    }

    private TitledBorder createSectionBorder(String title) {
        TitledBorder border = BorderFactory.createTitledBorder(
                new LineBorder(UITheme.BORDER_MUTED, 1, true),
                " " + title + " "
        );
        border.setTitleFont(UITheme.FONT_SMALL_BOLD);
        border.setTitleColor(UITheme.TEXT_ACCENT);
        return border;
    }

    private void initUI() {
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBackground(UITheme.BG_WINDOW);
        contentPanel.setBorder(new EmptyBorder(16, 20, 16, 20));

        // 1. Provider Selection Box
        JPanel providerPanel = new JPanel(new GridLayout(2, 1, 4, 4));
        providerPanel.setBackground(UITheme.BG_CARD);
        providerPanel.setBorder(new CompoundBorder(createSectionBorder("AI Provider"), new EmptyBorder(8, 12, 10, 12)));
        providerCombo.addActionListener(e -> onProviderChanged());

        JLabel providerLabel = new JLabel("Select Provider:");
        providerLabel.setFont(UITheme.FONT_SMALL);
        providerLabel.setForeground(UITheme.TEXT_SECONDARY);
        providerPanel.add(providerLabel);
        providerPanel.add(providerCombo);
        contentPanel.add(providerPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // 2. API Key Box
        JPanel keyPanel = new JPanel(new BorderLayout(6, 6));
        keyPanel.setBackground(UITheme.BG_CARD);
        keyPanel.setBorder(new CompoundBorder(createSectionBorder("API Key Configuration"), new EmptyBorder(8, 12, 10, 12)));

        JPanel keyInputs = new JPanel(new GridLayout(3, 1, 4, 6));
        keyInputs.setOpaque(false);
        keyInputs.add(apiKeyField);

        JPanel keyTools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        keyTools.setOpaque(false);
        showKeyCheck.addActionListener(e -> {
            if (showKeyCheck.isSelected()) {
                apiKeyField.setEchoChar((char) 0);
            } else {
                apiKeyField.setEchoChar('•');
            }
        });
        keyTools.add(showKeyCheck);

        JButton loadEnvBtn = new JButton("Load from Environment");
        UITheme.styleGhostButton(loadEnvBtn);
        loadEnvBtn.setFont(UITheme.FONT_SMALL);
        loadEnvBtn.setToolTipText("Checks GROQ_API_KEY, GEMINI_API_KEY, OPENAI_API_KEY, OPENROUTER_API_KEY, INTELLICHAT_API_KEY");
        loadEnvBtn.addActionListener(e -> loadFromEnvironment());
        keyTools.add(loadEnvBtn);

        keyInputs.add(keyTools);

        JPanel keyStorage = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        keyStorage.setOpaque(false);
        saveKeyButton.addActionListener(e -> saveKeySecurely());
        removeKeyButton.addActionListener(e -> removeSavedKey());
        keyStorage.add(saveKeyButton);
        keyStorage.add(removeKeyButton);
        keyStorage.add(keyStatusLabel);
        keyInputs.add(keyStorage);
        keyPanel.add(keyInputs, BorderLayout.CENTER);
        contentPanel.add(keyPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // 3. Advanced (Endpoint & Model) Box
        JPanel advancedPanel = new JPanel(new GridLayout(4, 1, 2, 4));
        advancedPanel.setBackground(UITheme.BG_CARD);
        advancedPanel.setBorder(new CompoundBorder(createSectionBorder("Endpoint & Model"), new EmptyBorder(8, 12, 10, 12)));

        JLabel endLabel = new JLabel("API Endpoint URL:");
        endLabel.setFont(UITheme.FONT_SMALL);
        endLabel.setForeground(UITheme.TEXT_SECONDARY);
        advancedPanel.add(endLabel);
        advancedPanel.add(endpointField);

        JLabel modLabel = new JLabel("Model Identifier:");
        modLabel.setFont(UITheme.FONT_SMALL);
        modLabel.setForeground(UITheme.TEXT_SECONDARY);
        advancedPanel.add(modLabel);
        advancedPanel.add(modelField);
        contentPanel.add(advancedPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // Status
        contentPanel.add(statusLabel);
        add(contentPanel, BorderLayout.CENTER);

        // Buttons Panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        buttonPanel.setBackground(UITheme.BG_SIDEBAR);
        buttonPanel.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.BORDER_SUBTLE),
                new EmptyBorder(4, 12, 4, 12)
        ));

        testButton.addActionListener(e -> testConnection());
        saveButton.addActionListener(e -> saveAndApply());

        JButton cancelButton = new JButton("Cancel");
        UITheme.styleGhostButton(cancelButton);
        cancelButton.addActionListener(e -> dispose());

        buttonPanel.add(testButton);
        buttonPanel.add(cancelButton);
        buttonPanel.add(saveButton);
        add(buttonPanel, BorderLayout.SOUTH);
    }

    private void loadCurrentConfig() {
        AIProviderConfig current = chatManager.getAiService().getConfig();
        setFieldsFrom(current);
        updateFieldsEnabled();
    }

    /**
     * Pushes a configuration into the form without letting the provider listener overwrite it.
     */
    private void setFieldsFrom(AIProviderConfig config) {
        loadingConfig = true;
        try {
            providerCombo.setSelectedItem(config.getProviderType());
            apiKeyField.setText(config.getApiKey());
            endpointField.setText(config.getEndpointUrl());
            modelField.setText(config.getModel());
        } finally {
            loadingConfig = false;
        }
        lastProvider = config.getProviderType();
    }

    /**
     * Called when the user picks a different provider. Endpoint and model are replaced with that
     * provider's defaults only when they are blank or still hold the previous provider's default,
     * so values the user typed are never silently discarded.
     */
    private void onProviderChanged() {
        AIProviderConfig.ProviderType selected = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        AIProviderConfig.ProviderType previous = lastProvider;
        lastProvider = selected;
        if (selected == null || loadingConfig) return;

        String currentEndpoint = endpointField.getText().trim();
        String currentModel = modelField.getText().trim();

        boolean endpointIsDefault = currentEndpoint.isEmpty()
                || (previous != null && currentEndpoint.equals(AIProviderConfig.defaultEndpointFor(previous)));
        boolean modelIsDefault = currentModel.isEmpty()
                || (previous != null && currentModel.equals(AIProviderConfig.defaultModelFor(previous)));

        if (endpointIsDefault) {
            endpointField.setText(AIProviderConfig.defaultEndpointFor(selected));
        }
        if (modelIsDefault) {
            modelField.setText(AIProviderConfig.defaultModelFor(selected));
        }
        if (selected == AIProviderConfig.ProviderType.MOCK || selected == AIProviderConfig.ProviderType.OLLAMA) {
            apiKeyField.setText("");
        }
        updateFieldsEnabled();
    }

    private void updateFieldsEnabled() {
        AIProviderConfig.ProviderType selected = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        boolean isMock = selected == AIProviderConfig.ProviderType.MOCK;
        boolean isOllama = selected == AIProviderConfig.ProviderType.OLLAMA;
        apiKeyField.setEnabled(!isMock && !isOllama);
        showKeyCheck.setEnabled(!isMock && !isOllama);
        endpointField.setEnabled(!isMock);
        modelField.setEnabled(!isMock);
        testButton.setEnabled(!isMock);
        refreshKeyStatus();
    }

    /**
     * Shows whether a key is configured for the selected provider, without ever displaying the key itself.
     * Environment variables take precedence over the saved key, so that case is reported first.
     */
    private void refreshKeyStatus() {
        AIProviderConfig.ProviderType selected = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        boolean keyApplies = selected != null && selected != AIProviderConfig.ProviderType.MOCK
                && selected != AIProviderConfig.ProviderType.OLLAMA;
        boolean vaultReady = apiKeyVault.isSupported();

        saveKeyButton.setEnabled(keyApplies && vaultReady);
        removeKeyButton.setEnabled(keyApplies && vaultReady);

        if (!keyApplies) {
            keyStatusLabel.setText("No API key needed for this provider.");
            keyStatusLabel.setForeground(UITheme.TEXT_SECONDARY);
        } else if (AIProviderConfig.environmentApiKeyFor(selected) != null) {
            keyStatusLabel.setText("✓ Key set by environment variable (takes precedence)");
            keyStatusLabel.setForeground(UITheme.COLOR_SUCCESS);
        } else if (!vaultReady) {
            keyStatusLabel.setText("System keyring unavailable. Use an environment variable.");
            keyStatusLabel.setForeground(UITheme.COLOR_DANGER);
        } else if (apiKeyVault.read(selected).isPresent()) {
            keyStatusLabel.setText("✓ Key saved in system keyring");
            keyStatusLabel.setForeground(UITheme.COLOR_SUCCESS);
        } else {
            keyStatusLabel.setText("No key saved");
            keyStatusLabel.setForeground(UITheme.TEXT_SECONDARY);
        }
    }

    private void saveKeySecurely() {
        AIProviderConfig.ProviderType type = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        String key = new String(apiKeyField.getPassword()).trim();
        if (type == null || key.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter an API key in the field first.", "Missing Key", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            apiKeyVault.save(type, key);
            statusLabel.setForeground(UITheme.COLOR_SUCCESS);
            statusLabel.setText("✓ API key saved to the system credential store.");
        } catch (IOException ex) {
            LOGGER.log(Level.WARNING, "Could not save API key to the credential store");
            statusLabel.setForeground(UITheme.COLOR_DANGER);
            statusLabel.setText("Could not save key: " + ex.getMessage());
        }
        refreshKeyStatus();
    }

    private void removeSavedKey() {
        AIProviderConfig.ProviderType type = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        if (type == null) return;
        int choice = JOptionPane.showConfirmDialog(this,
                "Remove the API key saved for " + type.getDisplayName() + " from the system credential store?",
                "Remove Saved Key", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            apiKeyVault.delete(type);
            statusLabel.setForeground(UITheme.COLOR_SUCCESS);
            statusLabel.setText("Saved key removed.");
        } catch (IOException ex) {
            LOGGER.log(Level.WARNING, "Could not remove saved API key");
            statusLabel.setForeground(UITheme.COLOR_DANGER);
            statusLabel.setText("Could not remove key: " + ex.getMessage());
        }
        refreshKeyStatus();
    }

    private void loadFromEnvironment() {
        AIProviderConfig envConfig = AIProviderConfig.fromEnvironment();
        if (!envConfig.isMock()) {
            setFieldsFrom(envConfig);
            updateFieldsEnabled();
            statusLabel.setForeground(UITheme.COLOR_SUCCESS);
            statusLabel.setText("✓ Loaded credentials from environment (" + envConfig.getProviderType().getDisplayName() + ")");
        } else {
            statusLabel.setForeground(UITheme.COLOR_DANGER);
            statusLabel.setText("No API key environment variables found (checked GROQ_API_KEY, GEMINI_API_KEY, etc.)");
        }
    }

    private void testConnection() {
        AIProviderConfig.ProviderType type = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        String key = new String(apiKeyField.getPassword()).trim();
        String endpoint = endpointField.getText().trim();
        String model = modelField.getText().trim();

        boolean localProvider = type == AIProviderConfig.ProviderType.OLLAMA
                || type == AIProviderConfig.ProviderType.CUSTOM;
        if (type != AIProviderConfig.ProviderType.MOCK && !localProvider && key.isBlank()) {
            JOptionPane.showMessageDialog(this, "Please enter an API key to test.", "Missing Key", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String validationError = AIProviderConfig.validationError(type, endpoint, model);
        if (validationError != null) {
            statusLabel.setForeground(UITheme.COLOR_DANGER);
            statusLabel.setText(validationError);
            JOptionPane.showMessageDialog(this, validationError, "Invalid Settings", JOptionPane.WARNING_MESSAGE);
            return;
        }

        testButton.setEnabled(false);
        testButton.setText("Testing...");
        statusLabel.setForeground(UITheme.TEXT_ACCENT);
        statusLabel.setText("Pinging " + type.getDisplayName() + " API...");

        AIProviderConfig testConfig = new AIProviderConfig(type, key, endpoint, model, 0.7);
        AIService testService = (type == AIProviderConfig.ProviderType.MOCK)
                ? new MockAIService(testConfig)
                : new LLMApiService(testConfig);

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                testService.testConnection();
                return null;
            }

            @Override
            protected void done() {
                testButton.setEnabled(true);
                testButton.setText("Test Connection");
                try {
                    get();
                    statusLabel.setForeground(UITheme.COLOR_SUCCESS);
                    statusLabel.setText("✓ Connection successful! Model answered properly.");
                    JOptionPane.showMessageDialog(SettingsDialog.this,
                            "Connection verified successfully!\nProvider: " + type.getDisplayName() + "\nModel: " + model,
                            "Success", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    statusLabel.setForeground(UITheme.COLOR_DANGER);
                    statusLabel.setText("Connection failed: " + cause.getMessage());
                    String tip = (cause instanceof AIException aie) ? aie.getTroubleshootingTip() : "Check credentials and endpoint.";
                    JOptionPane.showMessageDialog(SettingsDialog.this,
                            "Connection Test Failed:\n" + cause.getMessage() + (tip != null ? "\n\nTip: " + tip : ""),
                            "Connection Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void saveAndApply() {
        AIProviderConfig.ProviderType type = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        String key = new String(apiKeyField.getPassword()).trim();
        String endpoint = endpointField.getText().trim();
        String model = modelField.getText().trim();

        String validationError = AIProviderConfig.validationError(type, endpoint, model);
        if (validationError != null) {
            statusLabel.setForeground(UITheme.COLOR_DANGER);
            statusLabel.setText(validationError);
            JOptionPane.showMessageDialog(this, validationError, "Invalid Settings", JOptionPane.WARNING_MESSAGE);
            return;
        }

        AIProviderConfig newConfig = new AIProviderConfig(type, key, endpoint, model, 0.7);
        chatManager.setAIProvider(newConfig);

        try {
            AIProviderSettingsStore.defaultStore().save(newConfig);
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Could not save provider settings", e);
            JOptionPane.showMessageDialog(this,
                    "Settings were applied for this session, but could not be saved to disk:\n" + e.getMessage(),
                    "Save Warning", JOptionPane.WARNING_MESSAGE);
        }
        dispose();
    }
}
