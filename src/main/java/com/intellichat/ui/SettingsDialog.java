package com.intellichat.ui;

import com.intellichat.manager.ChatManager;
import com.intellichat.service.AIException;
import com.intellichat.service.AIProviderConfig;
import com.intellichat.service.AIService;
import com.intellichat.service.LLMApiService;
import com.intellichat.service.MockAIService;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import java.awt.*;

/**
 * Settings configuration dialog allowing users to configure API keys,
 * switch providers (Gemini, Groq, OpenAI, Ollama, Mock), and test connectivity.
 */
public class SettingsDialog extends JDialog {

    private final ChatManager chatManager;
    private final JComboBox<AIProviderConfig.ProviderType> providerCombo;
    private final JPasswordField apiKeyField;
    private final JCheckBox showKeyCheck;
    private final JTextField endpointField;
    private final JTextField modelField;
    private final JLabel statusLabel;
    private final JButton testButton;
    private final JButton saveButton;

    public SettingsDialog(JFrame parent, ChatManager chatManager) {
        super(parent, "IntelliChat — AI Provider & API Settings", true);
        this.chatManager = chatManager;

        setSize(560, 480);
        setLocationRelativeTo(parent);
        setResizable(false);
        setLayout(new BorderLayout(12, 12));

        // Form fields
        providerCombo = new JComboBox<>(AIProviderConfig.ProviderType.values());
        apiKeyField = new JPasswordField(24);
        showKeyCheck = new JCheckBox("Show API key");
        endpointField = new JTextField(24);
        modelField = new JTextField(20);
        statusLabel = new JLabel(" ");
        testButton = new JButton("Test Connection");
        saveButton = new JButton("Save & Apply");

        initUI();
        loadCurrentConfig();
    }

    private void initUI() {
        JPanel contentPanel = new JPanel();
        contentPanel.setLayout(new BoxLayout(contentPanel, BoxLayout.Y_AXIS));
        contentPanel.setBorder(new EmptyBorder(16, 20, 16, 20));

        // Provider Selection Box
        JPanel providerPanel = new JPanel(new GridLayout(2, 1, 4, 4));
        providerPanel.setBorder(new TitledBorder("AI Provider"));
        providerCombo.addActionListener(e -> onProviderChanged());
        providerPanel.add(new JLabel("Select Provider:"));
        providerPanel.add(providerCombo);
        contentPanel.add(providerPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // API Key Box
        JPanel keyPanel = new JPanel(new BorderLayout(6, 6));
        keyPanel.setBorder(new TitledBorder("API Key Configuration"));

        JPanel keyInputs = new JPanel(new GridLayout(2, 1, 4, 4));
        keyInputs.add(apiKeyField);

        JPanel keyTools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        showKeyCheck.addActionListener(e -> {
            if (showKeyCheck.isSelected()) {
                apiKeyField.setEchoChar((char) 0);
            } else {
                apiKeyField.setEchoChar('•');
            }
        });
        keyTools.add(showKeyCheck);

        JButton loadEnvBtn = new JButton("Load from Environment");
        loadEnvBtn.setToolTipText("Checks GROQ_API_KEY, GEMINI_API_KEY, OPENAI_API_KEY, INTELLICHAT_API_KEY");
        loadEnvBtn.addActionListener(e -> loadFromEnvironment());
        keyTools.add(loadEnvBtn);

        keyInputs.add(keyTools);
        keyPanel.add(keyInputs, BorderLayout.CENTER);
        contentPanel.add(keyPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // Advanced (Endpoint & Model) Box
        JPanel advancedPanel = new JPanel(new GridLayout(4, 1, 2, 4));
        advancedPanel.setBorder(new TitledBorder("Endpoint & Model"));

        advancedPanel.add(new JLabel("API Endpoint URL:"));
        advancedPanel.add(endpointField);
        advancedPanel.add(new JLabel("Model Identifier:"));
        advancedPanel.add(modelField);
        contentPanel.add(advancedPanel);
        contentPanel.add(Box.createVerticalStrut(10));

        // Status & Tips
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.PLAIN, 11f));
        contentPanel.add(statusLabel);

        add(contentPanel, BorderLayout.CENTER);

        // Buttons Panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        buttonPanel.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Color.LIGHT_GRAY),
                new EmptyBorder(4, 10, 4, 10)
        ));

        testButton.addActionListener(e -> testConnection());
        saveButton.addActionListener(e -> saveAndApply());
        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(e -> dispose());

        buttonPanel.add(testButton);
        buttonPanel.add(cancelButton);
        buttonPanel.add(saveButton);
        add(buttonPanel, BorderLayout.SOUTH);
    }

    private void loadCurrentConfig() {
        AIProviderConfig current = chatManager.getAiService().getConfig();
        providerCombo.setSelectedItem(current.getProviderType());
        apiKeyField.setText(current.getApiKey());
        endpointField.setText(current.getEndpointUrl());
        modelField.setText(current.getModel());
        updateFieldsEnabled();
    }

    private void onProviderChanged() {
        AIProviderConfig.ProviderType selected = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        if (selected == null) return;

        switch (selected) {
            case MOCK -> {
                apiKeyField.setText("");
                endpointField.setText("local://mock-service");
                modelField.setText("mock-intellichat-v1");
            }
            case GROQ -> {
                endpointField.setText("https://api.groq.com/openai/v1/chat/completions");
                modelField.setText("llama-3.3-70b-versatile");
            }
            case GEMINI -> {
                endpointField.setText("https://generativelanguage.googleapis.com/v1beta/openai/chat/completions");
                modelField.setText("gemini-1.5-flash");
            }
            case OPENAI -> {
                endpointField.setText("https://api.openai.com/v1/chat/completions");
                modelField.setText("gpt-4o-mini");
            }
            case CUSTOM -> {
                if (endpointField.getText().isBlank()) {
                    endpointField.setText("http://localhost:11434/v1/chat/completions");
                }
                if (modelField.getText().isBlank()) {
                    modelField.setText("llama3");
                }
            }
        }
        updateFieldsEnabled();
    }

    private void updateFieldsEnabled() {
        AIProviderConfig.ProviderType selected = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        boolean isMock = (selected == AIProviderConfig.ProviderType.MOCK);
        apiKeyField.setEnabled(!isMock);
        endpointField.setEnabled(!isMock);
        modelField.setEnabled(!isMock);
        testButton.setEnabled(!isMock);
    }

    private void loadFromEnvironment() {
        AIProviderConfig envConfig = AIProviderConfig.fromEnvironment();
        if (!envConfig.isMock()) {
            providerCombo.setSelectedItem(envConfig.getProviderType());
            apiKeyField.setText(envConfig.getApiKey());
            endpointField.setText(envConfig.getEndpointUrl());
            modelField.setText(envConfig.getModel());
            statusLabel.setForeground(new Color(20, 140, 60));
            statusLabel.setText("✓ Loaded credentials from environment (" + envConfig.getProviderType().getDisplayName() + ")");
        } else {
            statusLabel.setForeground(Color.RED);
            statusLabel.setText("No API key environment variables found (checked GROQ_API_KEY, GEMINI_API_KEY, etc.)");
        }
    }

    private void testConnection() {
        AIProviderConfig.ProviderType type = (AIProviderConfig.ProviderType) providerCombo.getSelectedItem();
        String key = new String(apiKeyField.getPassword()).trim();
        String endpoint = endpointField.getText().trim();
        String model = modelField.getText().trim();

        if (type != AIProviderConfig.ProviderType.MOCK && key.isBlank()) {
            JOptionPane.showMessageDialog(this, "Please enter an API key to test.", "Missing Key", JOptionPane.WARNING_MESSAGE);
            return;
        }

        testButton.setEnabled(false);
        testButton.setText("Testing...");
        statusLabel.setForeground(Color.BLUE);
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
                    statusLabel.setForeground(new Color(20, 140, 60));
                    statusLabel.setText("✓ Connection successful! Model answered properly.");
                    JOptionPane.showMessageDialog(SettingsDialog.this,
                            "Connection verified successfully!\nProvider: " + type.getDisplayName() + "\nModel: " + model,
                            "Success", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    statusLabel.setForeground(Color.RED);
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

        AIProviderConfig newConfig = new AIProviderConfig(type, key, endpoint, model, 0.7);
        chatManager.setAIProvider(newConfig);
        dispose();
    }
}
