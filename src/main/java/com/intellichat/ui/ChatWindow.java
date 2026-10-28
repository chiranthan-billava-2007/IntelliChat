package com.intellichat.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.intellichat.manager.ChatEventListener;
import com.intellichat.manager.ChatManager;
import com.intellichat.model.ChatMessage;
import com.intellichat.model.ChatSession;
import com.intellichat.model.ResponseStyle;
import com.intellichat.service.AIService;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

/**
 * Main application window for IntelliChat.
 * Features a modern split layout with a conversational history sidebar,
 * customizable response style selector, formatted message bubbles, typing indicators,
 * and robust EDT-safe asynchronous message dispatch.
 */
public class ChatWindow extends JFrame implements ChatEventListener {

    private final ChatManager chatManager;
    private boolean isDarkTheme = true;

    // Sidebar components
    private DefaultListModel<ChatSession> sessionListModel;
    private JList<ChatSession> sessionList;
    private JLabel providerStatusLabel;

    // Main Chat components
    private JLabel currentTitleLabel;
    private JComboBox<ResponseStyle> styleComboBox;
    private JPanel messagesContainer;
    private JScrollPane messagesScrollPane;
    private TypingIndicatorPanel typingIndicator;
    private JTextArea inputArea;
    private JButton sendButton;
    private JButton clearButton;
    private JButton themeToggleButton;

    public ChatWindow(ChatManager chatManager) {
        super("IntelliChat — AI Desktop Assistant");
        this.chatManager = chatManager;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1020, 720);
        setMinimumSize(new Dimension(800, 560));
        setLocationRelativeTo(null);

        chatManager.addListener(this);

        initUI();
        registerKeyboardShortcuts();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                chatManager.shutdown();
            }
        });

        // Initial view population
        refreshSessionsList(chatManager.getAllSessions());
        renderCurrentSessionMessages(chatManager.getCurrentSession());
        updateProviderStatus(chatManager.getAiService());
    }

    private void initUI() {
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        splitPane.setDividerLocation(260);
        splitPane.setDividerSize(4);
        splitPane.setContinuousLayout(true);

        splitPane.setLeftComponent(createSidebarPanel());
        splitPane.setRightComponent(createMainChatPanel());

        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(splitPane, BorderLayout.CENTER);
    }

    // =========================================================================
    // Sidebar: Conversation History & Provider Settings
    // =========================================================================
    private JPanel createSidebarPanel() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBorder(new EmptyBorder(12, 10, 10, 10));

        // Top: App branding + New Chat Button
        JPanel topBox = new JPanel(new BorderLayout(0, 10));
        topBox.setOpaque(false);

        JLabel brandLabel = new JLabel("🤖 IntelliChat", JLabel.LEFT);
        brandLabel.setFont(brandLabel.getFont().deriveFont(Font.BOLD, 16f));
        topBox.add(brandLabel, BorderLayout.NORTH);

        JButton newChatBtn = new JButton("➕  New Chat");
        newChatBtn.setFont(newChatBtn.getFont().deriveFont(Font.BOLD, 13f));
        newChatBtn.setFocusable(false);
        newChatBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        newChatBtn.addActionListener(e -> chatManager.createNewSession());
        topBox.add(newChatBtn, BorderLayout.CENTER);

        sidebar.add(topBox, BorderLayout.NORTH);

        // Center: Scrollable Session History List
        sessionListModel = new DefaultListModel<>();
        sessionList = new JList<>(sessionListModel);
        sessionList.setCellRenderer(new SessionListRenderer(isDarkTheme));
        sessionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sessionList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                ChatSession selected = sessionList.getSelectedValue();
                if (selected != null && !selected.getId().equals(chatManager.getCurrentSession().getId())) {
                    chatManager.selectSession(selected.getId());
                }
            }
        });

        // Context menu for Rename / Delete session
        setupSessionContextMenu();

        JScrollPane sessionScrollPane = new JScrollPane(sessionList);
        sessionScrollPane.setBorder(new CompoundBorder(
                new EmptyBorder(8, 0, 8, 0),
                new LineBorder(isDarkTheme ? new Color(50, 55, 65) : new Color(220, 225, 230), 1, true)
        ));
        sidebar.add(sessionScrollPane, BorderLayout.CENTER);

        // Bottom: Provider Status Pill + Settings Button
        JPanel bottomBox = new JPanel(new BorderLayout(4, 6));
        bottomBox.setOpaque(false);
        bottomBox.setBorder(new EmptyBorder(6, 0, 0, 0));

        providerStatusLabel = new JLabel("Mock AI (Demo)", JLabel.LEFT);
        providerStatusLabel.setFont(providerStatusLabel.getFont().deriveFont(Font.PLAIN, 11f));
        providerStatusLabel.setForeground(isDarkTheme ? new Color(180, 200, 220) : Color.DARK_GRAY);
        bottomBox.add(providerStatusLabel, BorderLayout.NORTH);

        JButton settingsBtn = new JButton("⚙️  API Settings");
        settingsBtn.setFocusable(false);
        settingsBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        settingsBtn.addActionListener(e -> openSettingsDialog());
        bottomBox.add(settingsBtn, BorderLayout.CENTER);

        sidebar.add(bottomBox, BorderLayout.SOUTH);
        return sidebar;
    }

    private void setupSessionContextMenu() {
        JPopupMenu contextMenu = new JPopupMenu();

        JMenuItem renameItem = new JMenuItem("Rename Conversation");
        renameItem.addActionListener(e -> {
            ChatSession selected = sessionList.getSelectedValue();
            if (selected != null) {
                String newTitle = JOptionPane.showInputDialog(
                        this,
                        "Enter new conversation title:",
                        selected.getTitle()
                );
                if (newTitle != null && !newTitle.isBlank()) {
                    chatManager.renameSession(selected.getId(), newTitle.trim());
                }
            }
        });
        contextMenu.add(renameItem);

        JMenuItem deleteItem = new JMenuItem("Delete Conversation");
        deleteItem.addActionListener(e -> {
            ChatSession selected = sessionList.getSelectedValue();
            if (selected != null) {
                int confirm = JOptionPane.showConfirmDialog(
                        this,
                        "Delete conversation \"" + selected.getTitle() + "\"?",
                        "Confirm Deletion",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (confirm == JOptionPane.YES_OPTION) {
                    chatManager.deleteSession(selected.getId());
                }
            }
        });
        contextMenu.add(deleteItem);

        sessionList.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) {
                    int index = sessionList.locationToIndex(e.getPoint());
                    if (index >= 0) {
                        sessionList.setSelectedIndex(index);
                        contextMenu.show(sessionList, e.getX(), e.getY());
                    }
                }
            }
        });
    }

    // =========================================================================
    // Main Chat View: Toolbar, Message Stream, and Input Area
    // =========================================================================
    private JPanel createMainChatPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());

        // 1. Top Toolbar
        JPanel toolbar = new JPanel(new BorderLayout(8, 0));
        toolbar.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, isDarkTheme ? new Color(50, 55, 65) : new Color(220, 225, 230)),
                new EmptyBorder(10, 16, 10, 16)
        ));

        currentTitleLabel = new JLabel("Welcome to IntelliChat");
        currentTitleLabel.setFont(currentTitleLabel.getFont().deriveFont(Font.BOLD, 14f));
        toolbar.add(currentTitleLabel, BorderLayout.WEST);

        JPanel controlsRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controlsRight.setOpaque(false);

        JLabel styleLabel = new JLabel("Style:");
        styleLabel.setFont(styleLabel.getFont().deriveFont(Font.PLAIN, 12f));
        controlsRight.add(styleLabel);

        styleComboBox = new JComboBox<>(ResponseStyle.values());
        styleComboBox.setSelectedItem(ResponseStyle.DETAILED);
        styleComboBox.setFocusable(false);
        styleComboBox.setToolTipText("Select response style: Simple (concise) or Detailed (in-depth)");
        controlsRight.add(styleComboBox);

        clearButton = new JButton("🧹 Clear");
        clearButton.setToolTipText("Clear all messages in the current conversation");
        clearButton.setFocusable(false);
        clearButton.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "Clear all messages in the current conversation?",
                    "Clear Conversation",
                    JOptionPane.YES_NO_OPTION
            );
            if (confirm == JOptionPane.YES_OPTION) {
                chatManager.clearCurrentConversation();
            }
        });
        controlsRight.add(clearButton);

        themeToggleButton = new JButton(isDarkTheme ? "☀️ Light" : "🌙 Dark");
        themeToggleButton.setToolTipText("Toggle light/dark appearance");
        themeToggleButton.setFocusable(false);
        themeToggleButton.addActionListener(e -> toggleTheme());
        controlsRight.add(themeToggleButton);

        toolbar.add(controlsRight, BorderLayout.EAST);
        mainPanel.add(toolbar, BorderLayout.NORTH);

        // 2. Center Message View
        messagesContainer = new JPanel();
        messagesContainer.setLayout(new BoxLayout(messagesContainer, BoxLayout.Y_AXIS));
        messagesContainer.setOpaque(false);

        messagesScrollPane = new JScrollPane(messagesContainer);
        messagesScrollPane.setBorder(null);
        messagesScrollPane.getVerticalScrollBar().setUnitIncrement(16);
        messagesScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        JPanel centerWrapper = new JPanel(new BorderLayout());
        centerWrapper.add(messagesScrollPane, BorderLayout.CENTER);

        typingIndicator = new TypingIndicatorPanel(isDarkTheme);
        centerWrapper.add(typingIndicator, BorderLayout.SOUTH);

        mainPanel.add(centerWrapper, BorderLayout.CENTER);

        // 3. Bottom Input Box
        JPanel inputContainer = new JPanel(new BorderLayout(8, 0));
        inputContainer.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, isDarkTheme ? new Color(50, 55, 65) : new Color(220, 225, 230)),
                new EmptyBorder(12, 16, 12, 16)
        ));

        inputArea = new JTextArea(3, 40);
        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setFont(inputArea.getFont().deriveFont(13f));
        inputArea.setBorder(new EmptyBorder(6, 8, 6, 8));

        // Enter sends message; Shift+Enter inserts newline
        inputArea.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    if (e.isShiftDown()) {
                        // Allow newline
                    } else {
                        e.consume();
                        handleSendMessage();
                    }
                }
            }
        });

        JScrollPane inputScroll = new JScrollPane(inputArea);
        inputScroll.setBorder(new LineBorder(isDarkTheme ? new Color(65, 75, 90) : new Color(200, 205, 215), 1, true));
        inputContainer.add(inputScroll, BorderLayout.CENTER);

        sendButton = new JButton("Send ⬆");
        sendButton.setFont(sendButton.getFont().deriveFont(Font.BOLD, 13f));
        sendButton.setFocusable(false);
        sendButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        sendButton.setPreferredSize(new Dimension(90, 48));
        sendButton.addActionListener(e -> handleSendMessage());
        inputContainer.add(sendButton, BorderLayout.EAST);

        mainPanel.add(inputContainer, BorderLayout.SOUTH);

        return mainPanel;
    }

    private void handleSendMessage() {
        String text = inputArea.getText().trim();
        if (text.isBlank()) {
            return;
        }

        ResponseStyle selectedStyle = (ResponseStyle) styleComboBox.getSelectedItem();
        if (selectedStyle == null) {
            selectedStyle = ResponseStyle.DETAILED;
        }

        inputArea.setText("");
        chatManager.sendMessage(text, selectedStyle);
    }

    private void registerKeyboardShortcuts() {
        JRootPane root = getRootPane();
        InputMap inputMap = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = root.getActionMap();

        // Ctrl+N for New Chat
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_N, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "newChat");
        actionMap.put("newChat", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                chatManager.createNewSession();
            }
        });

        // Ctrl+L for Clear Chat
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_L, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "clearChat");
        actionMap.put("clearChat", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                chatManager.clearCurrentConversation();
            }
        });

        // Ctrl+Comma for Settings
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "openSettings");
        actionMap.put("openSettings", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                openSettingsDialog();
            }
        });
    }

    private void openSettingsDialog() {
        SettingsDialog dialog = new SettingsDialog(this, chatManager);
        dialog.setVisible(true);
    }

    private void toggleTheme() {
        isDarkTheme = !isDarkTheme;
        try {
            if (isDarkTheme) {
                UIManager.setLookAndFeel(new FlatDarkLaf());
                themeToggleButton.setText("☀️ Light");
            } else {
                UIManager.setLookAndFeel(new FlatLightLaf());
                themeToggleButton.setText("🌙 Dark");
            }
            SwingUtilities.updateComponentTreeUI(this);
            sessionList.setCellRenderer(new SessionListRenderer(isDarkTheme));
            renderCurrentSessionMessages(chatManager.getCurrentSession());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void renderCurrentSessionMessages(ChatSession session) {
        messagesContainer.removeAll();
        if (session != null) {
            currentTitleLabel.setText(session.getTitle());
            for (ChatMessage msg : session.getMessages()) {
                messagesContainer.add(new MessageBubblePanel(msg, isDarkTheme));
            }
        } else {
            currentTitleLabel.setText("No Conversation Selected");
        }
        messagesContainer.revalidate();
        messagesContainer.repaint();
        scrollToBottom();
    }

    private void appendMessage(ChatMessage msg) {
        messagesContainer.add(new MessageBubblePanel(msg, isDarkTheme));
        messagesContainer.revalidate();
        messagesContainer.repaint();
        scrollToBottom();
    }

    private void scrollToBottom() {
        SwingUtilities.invokeLater(() -> {
            JScrollBar vertical = messagesScrollPane.getVerticalScrollBar();
            vertical.setValue(vertical.getMaximum());
        });
    }

    private void refreshSessionsList(List<ChatSession> sessions) {
        sessionListModel.clear();
        for (ChatSession s : sessions) {
            sessionListModel.addElement(s);
        }
        if (chatManager.getCurrentSession() != null) {
            sessionList.setSelectedValue(chatManager.getCurrentSession(), true);
        }
    }

    private void updateProviderStatus(AIService service) {
        if (service == null) return;
        String name = service.getProviderName();
        if (service.isConfigured()) {
            providerStatusLabel.setText("🟢 " + name);
            providerStatusLabel.setForeground(isDarkTheme ? new Color(130, 220, 160) : new Color(20, 120, 50));
        } else {
            providerStatusLabel.setText("🟡 " + name + " (No Key)");
            providerStatusLabel.setForeground(isDarkTheme ? new Color(240, 200, 120) : new Color(160, 110, 20));
        }
    }

    // =========================================================================
    // ChatEventListener Implementation (Safely scheduled on EDT)
    // =========================================================================
    @Override
    public void onSessionSelected(ChatSession session) {
        SwingUtilities.invokeLater(() -> {
            renderCurrentSessionMessages(session);
            sessionList.setSelectedValue(session, true);
        });
    }

    @Override
    public void onSessionsListChanged(List<ChatSession> allSessions) {
        SwingUtilities.invokeLater(() -> refreshSessionsList(allSessions));
    }

    @Override
    public void onMessageAdded(ChatSession session, ChatMessage message) {
        SwingUtilities.invokeLater(() -> {
            if (session.getId().equals(chatManager.getCurrentSession().getId())) {
                appendMessage(message);
            }
        });
    }

    @Override
    public void onGenerationStateChanged(boolean isGenerating) {
        SwingUtilities.invokeLater(() -> {
            if (isGenerating) {
                typingIndicator.startAnimation();
                sendButton.setEnabled(false);
                sendButton.setText("Thinking...");
                clearButton.setEnabled(false);
            } else {
                typingIndicator.stopAnimation();
                sendButton.setEnabled(true);
                sendButton.setText("Send ⬆");
                clearButton.setEnabled(true);
                inputArea.requestFocusInWindow();
            }
        });
    }

    @Override
    public void onError(String title, String message, String tip) {
        SwingUtilities.invokeLater(() -> {
            String fullMsg = message + (tip != null ? "\n\nTip: " + tip : "");
            JOptionPane.showMessageDialog(this, fullMsg, title, JOptionPane.ERROR_MESSAGE);
        });
    }

    @Override
    public void onProviderChanged(AIService newService) {
        SwingUtilities.invokeLater(() -> updateProviderStatus(newService));
    }
}
