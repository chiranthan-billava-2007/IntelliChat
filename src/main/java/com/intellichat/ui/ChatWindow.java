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
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Polished, modern desktop AI chat window for IntelliChat.
 * Designed with a dark charcoal aesthetic, restrained sapphire-indigo accent,
 * conversation history sidebar, welcome screen with suggested prompts,
 * responsive layout, and thread-safe EDT operations.
 */
public class ChatWindow extends JFrame implements ChatEventListener {

    private final ChatManager chatManager;
    private boolean isDarkTheme = true;

    // Sidebar components
    private DefaultListModel<ChatSession> sessionListModel;
    private JList<ChatSession> sessionList;
    private JTextField conversationSearchField;
    private List<ChatSession> allSessions = List.of();
    private JLabel providerStatusLabel;
    private JButton newChatBtn;
    private JButton settingsBtn;

    // Main Chat components
    private JLabel currentTitleLabel;
    private JComboBox<ResponseStyle> styleComboBox;
    private JPanel messagesContainer;
    private JScrollPane messagesScrollPane;
    private JPanel centerContentWrapper;
    private TypingIndicatorPanel typingIndicator;
    private int renderedTranscriptWidth = -1;

    // Composer components
    private JPanel composerCard;
    private JTextArea inputArea;
    private JButton sendButton;
    private JButton clearButton;
    private JButton themeToggleButton;
    private JLabel hintLabel;

    public ChatWindow(ChatManager chatManager) {
        super("IntelliChat — AI Desktop Assistant");
        this.chatManager = chatManager;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1180, 780);
        setMinimumSize(new Dimension(920, 620));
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
        splitPane.setDividerLocation(248);
        splitPane.setDividerSize(1);
        splitPane.setBorder(null);
        splitPane.setContinuousLayout(true);

        JPanel sidebar = createSidebarPanel();
        JPanel mainChat = createMainChatPanel();

        sidebar.setMinimumSize(new Dimension(220, 400));
        mainChat.setMinimumSize(new Dimension(500, 400));

        splitPane.setLeftComponent(sidebar);
        splitPane.setRightComponent(mainChat);

        getContentPane().setBackground(UITheme.BG_WINDOW);
        getContentPane().setLayout(new BorderLayout());
        getContentPane().add(splitPane, BorderLayout.CENTER);
    }

    // =========================================================================
    // Sidebar: Branding, New Chat, Conversation History, & API Settings
    // =========================================================================
    private JPanel createSidebarPanel() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(UITheme.BG_SIDEBAR);
        sidebar.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, UITheme.BORDER_SUBTLE),
                new EmptyBorder(16, 12, 12, 12)
        ));

        // Top: Branding & New Chat button
        JPanel topBox = new JPanel(new BorderLayout(0, 12));
        topBox.setOpaque(false);

        JPanel brandPanel = new JPanel(new GridLayout(2, 1, 0, 2));
        brandPanel.setOpaque(false);

        JLabel brandLabel = new JLabel("IntelliChat");
        brandLabel.setFont(UITheme.FONT_TITLE);
        brandLabel.setForeground(UITheme.TEXT_PRIMARY);

        JLabel subBrandLabel = new JLabel("AI Desktop Assistant");
        subBrandLabel.setFont(UITheme.FONT_SMALL);
        subBrandLabel.setForeground(UITheme.TEXT_MUTED);

        brandPanel.add(brandLabel);
        brandPanel.add(subBrandLabel);
        topBox.add(brandPanel, BorderLayout.NORTH);

        newChatBtn = new JButton("+  New chat");
        UITheme.styleActionButton(newChatBtn, true);
        newChatBtn.setPreferredSize(new Dimension(100, 36));
        newChatBtn.addActionListener(e -> chatManager.createNewSession());
        topBox.add(newChatBtn, BorderLayout.CENTER);

        sidebar.add(topBox, BorderLayout.NORTH);

        // Center: Searchable conversation history
        JPanel historyPanel = new JPanel(new BorderLayout(0, 8));
        historyPanel.setOpaque(false);

        JPanel historyHeader = new JPanel(new BorderLayout());
        historyHeader.setOpaque(false);
        JLabel historyLabel = new JLabel("CONVERSATIONS");
        historyLabel.setFont(UITheme.FONT_SMALL_BOLD);
        historyLabel.setForeground(UITheme.TEXT_MUTED);
        historyHeader.add(historyLabel, BorderLayout.WEST);

        conversationSearchField = new JTextField();
        conversationSearchField.setFont(UITheme.FONT_BODY);
        conversationSearchField.setForeground(UITheme.TEXT_PRIMARY);
        conversationSearchField.setBackground(UITheme.BG_INPUT);
        conversationSearchField.setCaretColor(UITheme.TEXT_PRIMARY);
        conversationSearchField.setToolTipText("Search conversations");
        conversationSearchField.putClientProperty("JTextField.placeholderText", "Search conversations");
        conversationSearchField.setBorder(new CompoundBorder(
                new LineBorder(UITheme.BORDER_MUTED, 1, true),
                new EmptyBorder(7, 10, 7, 10)
        ));
        conversationSearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filterSessions(); }
            @Override public void removeUpdate(DocumentEvent e) { filterSessions(); }
            @Override public void changedUpdate(DocumentEvent e) { filterSessions(); }
        });
        JPanel historyTools = new JPanel(new BorderLayout(0, 8));
        historyTools.setOpaque(false);
        historyTools.add(historyHeader, BorderLayout.NORTH);
        historyTools.add(conversationSearchField, BorderLayout.CENTER);
        historyPanel.add(historyTools, BorderLayout.NORTH);

        sessionListModel = new DefaultListModel<>();
        sessionList = new JList<>(sessionListModel);
        sessionList.setBackground(UITheme.BG_SIDEBAR);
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

        setupSessionContextMenu();

        JScrollPane sessionScrollPane = new JScrollPane(sessionList);
        sessionScrollPane.setBackground(UITheme.BG_SIDEBAR);
        sessionScrollPane.getViewport().setBackground(UITheme.BG_SIDEBAR);
        sessionScrollPane.setBorder(new CompoundBorder(
                new EmptyBorder(10, 0, 10, 0),
                new LineBorder(UITheme.BORDER_SUBTLE, 1, true)
        ));
        sessionScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        historyPanel.add(sessionScrollPane, BorderLayout.CENTER);
        sidebar.add(historyPanel, BorderLayout.CENTER);

        // Bottom: Status Pill + Settings Button
        JPanel bottomBox = new JPanel(new BorderLayout(0, 8));
        bottomBox.setOpaque(false);
        bottomBox.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UITheme.BORDER_SUBTLE),
                new EmptyBorder(10, 0, 0, 0)
        ));

        providerStatusLabel = new JLabel("Mock AI (Demo)", JLabel.LEFT);
        providerStatusLabel.setFont(UITheme.FONT_SMALL);
        providerStatusLabel.setForeground(UITheme.TEXT_SECONDARY);
        bottomBox.add(providerStatusLabel, BorderLayout.NORTH);

        settingsBtn = new JButton("API settings");
        UITheme.styleActionButton(settingsBtn, false);
        settingsBtn.setPreferredSize(new Dimension(100, 34));
        settingsBtn.addActionListener(e -> openSettingsDialog());
        bottomBox.add(settingsBtn, BorderLayout.CENTER);

        sidebar.add(bottomBox, BorderLayout.SOUTH);
        return sidebar;
    }

    private void setupSessionContextMenu() {
        JPopupMenu contextMenu = new JPopupMenu();
        contextMenu.setBackground(UITheme.BG_CARD);
        contextMenu.setBorder(new LineBorder(UITheme.BORDER_MUTED, 1));

        JMenuItem renameItem = new JMenuItem("Rename Conversation");
        renameItem.setFont(UITheme.FONT_BODY);
        renameItem.setBackground(UITheme.BG_CARD);
        renameItem.setForeground(UITheme.TEXT_PRIMARY);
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
        deleteItem.setFont(UITheme.FONT_BODY);
        deleteItem.setBackground(UITheme.BG_CARD);
        deleteItem.setForeground(UITheme.COLOR_DANGER);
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
    // Main Chat View: Toolbar, Message Stream / Welcome Screen, & Composer
    // =========================================================================
    private JPanel createMainChatPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(UITheme.BG_MAIN_PANEL);

        // 1. Top Toolbar
        JPanel toolbar = new JPanel(new BorderLayout(8, 0));
        toolbar.setBackground(UITheme.BG_MAIN_PANEL);
        toolbar.setBorder(new CompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UITheme.BORDER_SUBTLE),
                new EmptyBorder(10, 20, 10, 20)
        ));

        currentTitleLabel = new JLabel("Welcome to IntelliChat");
        currentTitleLabel.setFont(UITheme.FONT_TITLE);
        currentTitleLabel.setForeground(UITheme.TEXT_PRIMARY);
        toolbar.add(currentTitleLabel, BorderLayout.WEST);

        JPanel controlsRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controlsRight.setOpaque(false);

        JLabel styleLabel = new JLabel("Response");
        styleLabel.setFont(UITheme.FONT_SMALL);
        styleLabel.setForeground(UITheme.TEXT_MUTED);
        controlsRight.add(styleLabel);

        styleComboBox = new JComboBox<>(ResponseStyle.values());
        styleComboBox.setSelectedItem(ResponseStyle.DETAILED);
        styleComboBox.setFont(UITheme.FONT_SMALL);
        styleComboBox.setBackground(UITheme.BG_CARD);
        styleComboBox.setForeground(UITheme.TEXT_PRIMARY);
        styleComboBox.setFocusable(false);
        styleComboBox.setToolTipText("Select response style: Simple (concise) or Detailed (in-depth)");
        controlsRight.add(styleComboBox);

        clearButton = new JButton("Clear");
        UITheme.styleGhostButton(clearButton);
        clearButton.setToolTipText("Clear all messages in this conversation");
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

        themeToggleButton = new JButton(isDarkTheme ? "Light theme" : "Dark theme");
        UITheme.styleGhostButton(themeToggleButton);
        themeToggleButton.setToolTipText("Toggle appearance theme");
        themeToggleButton.addActionListener(e -> toggleTheme());
        controlsRight.add(themeToggleButton);

        toolbar.add(controlsRight, BorderLayout.EAST);
        mainPanel.add(toolbar, BorderLayout.NORTH);

        // 2. Center Message View & Welcome Screen Container
        messagesContainer = new JPanel();
        messagesContainer.setLayout(new BoxLayout(messagesContainer, BoxLayout.Y_AXIS));
        messagesContainer.setBackground(UITheme.BG_MAIN_PANEL);

        messagesScrollPane = new JScrollPane(messagesContainer);
        messagesScrollPane.setBackground(UITheme.BG_MAIN_PANEL);
        messagesScrollPane.getViewport().setBackground(UITheme.BG_MAIN_PANEL);
        messagesScrollPane.setBorder(null);
        messagesScrollPane.getVerticalScrollBar().setUnitIncrement(16);
        messagesScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

        centerContentWrapper = new JPanel(new BorderLayout());
        centerContentWrapper.setBackground(UITheme.BG_MAIN_PANEL);
        centerContentWrapper.add(messagesScrollPane, BorderLayout.CENTER);

        typingIndicator = new TypingIndicatorPanel(isDarkTheme);
        centerContentWrapper.add(typingIndicator, BorderLayout.SOUTH);

        messagesContainer.setBorder(new EmptyBorder(20, 40, 24, 40));
        messagesScrollPane.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int width = transcriptWidth();
                if (width != renderedTranscriptWidth) {
                    renderCurrentSessionMessages(chatManager.getCurrentSession());
                }
            }
        });

        mainPanel.add(centerContentWrapper, BorderLayout.CENTER);

        // 3. Bottom Modern Message Composer Card
        JPanel bottomContainer = new JPanel(new BorderLayout());
        bottomContainer.setBackground(UITheme.BG_MAIN_PANEL);
        bottomContainer.setBorder(new EmptyBorder(8, 20, 16, 20));

        composerCard = new JPanel(new BorderLayout(8, 6));
        composerCard.setBackground(UITheme.BG_COMPOSER);
        composerCard.setBorder(new CompoundBorder(
                new LineBorder(UITheme.BORDER_MUTED, 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));

        inputArea = new JTextArea(4, 40);
        inputArea.setLineWrap(true);
        inputArea.setWrapStyleWord(true);
        inputArea.setFont(UITheme.FONT_BODY);
        inputArea.setBackground(UITheme.BG_COMPOSER);
        inputArea.setForeground(UITheme.TEXT_PRIMARY);
        inputArea.setCaretColor(UITheme.TEXT_PRIMARY);
        inputArea.setBorder(new EmptyBorder(4, 4, 4, 4));
        inputArea.putClientProperty("JTextArea.placeholderText", "Message IntelliChat…");

        // Subtle composer border highlight on focus
        inputArea.addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                composerCard.setBorder(new CompoundBorder(
                        new LineBorder(UITheme.BORDER_FOCUS, 1, true),
                        new EmptyBorder(8, 12, 8, 12)
                ));
            }

            @Override
            public void focusLost(FocusEvent e) {
                composerCard.setBorder(new CompoundBorder(
                        new LineBorder(UITheme.BORDER_MUTED, 1, true),
                        new EmptyBorder(8, 12, 8, 12)
                ));
            }
        });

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
        inputScroll.setBorder(null);
        inputScroll.setOpaque(false);
        inputScroll.getViewport().setOpaque(false);
        composerCard.add(inputScroll, BorderLayout.CENTER);

        // Bottom Action Bar: Shortcut hint + Send button
        JPanel composerFooter = new JPanel(new BorderLayout(8, 0));
        composerFooter.setOpaque(false);

        hintLabel = new JLabel("Enter to send  ·  Shift+Enter for a new line");
        hintLabel.setFont(UITheme.FONT_SMALL);
        hintLabel.setForeground(UITheme.TEXT_MUTED);
        composerFooter.add(hintLabel, BorderLayout.WEST);

        sendButton = new JButton("Send");
        UITheme.styleActionButton(sendButton, true);
        sendButton.setPreferredSize(new Dimension(86, 32));
        sendButton.setEnabled(false);
        sendButton.addActionListener(e -> handleSendMessage());
        composerFooter.add(sendButton, BorderLayout.EAST);

        inputArea.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updateSendButton(); }
            @Override public void removeUpdate(DocumentEvent e) { updateSendButton(); }
            @Override public void changedUpdate(DocumentEvent e) { updateSendButton(); }
        });

        composerCard.add(composerFooter, BorderLayout.SOUTH);
        bottomContainer.add(composerCard, BorderLayout.CENTER);
        mainPanel.add(bottomContainer, BorderLayout.SOUTH);

        return mainPanel;
    }

    // =========================================================================
    // Clean Welcome Screen with Suggested Prompts
    // =========================================================================
    private JPanel createWelcomeScreen() {
        JPanel welcomePanel = new JPanel();
        welcomePanel.setLayout(new BoxLayout(welcomePanel, BoxLayout.Y_AXIS));
        welcomePanel.setBackground(UITheme.BG_MAIN_PANEL);
        welcomePanel.setBorder(new EmptyBorder(40, 24, 20, 24));

        JLabel titleLabel = new JLabel("Start a conversation", JLabel.CENTER);
        titleLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        titleLabel.setForeground(UITheme.TEXT_PRIMARY);
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        welcomePanel.add(titleLabel);
        welcomePanel.add(Box.createVerticalStrut(6));

        JLabel subLabel = new JLabel("Ask a question or choose a starter below.", JLabel.CENTER);
        subLabel.setFont(UITheme.FONT_BODY);
        subLabel.setForeground(UITheme.TEXT_MUTED);
        subLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        welcomePanel.add(subLabel);
        welcomePanel.add(Box.createVerticalStrut(30));

        // 2x2 Suggested Prompts Grid
        JPanel grid = new JPanel(new GridLayout(2, 2, 12, 12));
        grid.setOpaque(false);
        grid.setMaximumSize(new Dimension(720, 160));
        grid.setAlignmentX(Component.CENTER_ALIGNMENT);

        grid.add(createPromptChip("Concurrency", "Explain Java virtual threads and concurrency in Java 21+"));
        grid.add(createPromptChip("Swing & EDT", "How does Swing's Event Dispatch Thread work?"));
        grid.add(createPromptChip("Code debugging", "Help me understand and debug a NullPointerException"));
        grid.add(createPromptChip("Architecture", "Explain clean architecture and separation of concerns"));

        welcomePanel.add(grid);
        return welcomePanel;
    }

    private JPanel createPromptChip(String category, String promptText) {
        JPanel chip = new JPanel(new BorderLayout(0, 4));
        chip.setBackground(UITheme.BG_CARD);
        chip.setBorder(new CompoundBorder(
                new LineBorder(UITheme.BORDER_MUTED, 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel catLabel = new JLabel(category);
        catLabel.setFont(UITheme.FONT_SMALL_BOLD);
        catLabel.setForeground(UITheme.TEXT_ACCENT);

        JLabel promptLabel = new JLabel("<html>" + promptText + "</html>");
        promptLabel.setFont(UITheme.FONT_SMALL);
        promptLabel.setForeground(UITheme.TEXT_SECONDARY);

        chip.add(catLabel, BorderLayout.NORTH);
        chip.add(promptLabel, BorderLayout.CENTER);

        // Hover effect & click dispatch
        chip.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                chip.setBackground(UITheme.BG_CARD_HOVER);
                chip.setBorder(new CompoundBorder(
                        new LineBorder(UITheme.BORDER_FOCUS, 1, true),
                        new EmptyBorder(10, 14, 10, 14)
                ));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                chip.setBackground(UITheme.BG_CARD);
                chip.setBorder(new CompoundBorder(
                        new LineBorder(UITheme.BORDER_MUTED, 1, true),
                        new EmptyBorder(10, 14, 10, 14)
                ));
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                inputArea.setText(promptText);
                handleSendMessage();
            }
        });

        return chip;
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

    private void updateSendButton() {
        if (sendButton != null && inputArea != null) {
            sendButton.setEnabled(!inputArea.getText().isBlank() && !chatManager.isGenerating());
        }
    }

    private int transcriptWidth() {
        if (messagesScrollPane == null) return 720;
        int viewportWidth = messagesScrollPane.getViewport().getWidth();
        if (viewportWidth <= 0) return 720;
        return Math.max(320, Math.min(820, viewportWidth - 80));
    }

    private void registerKeyboardShortcuts() {
        JRootPane root = getRootPane();
        InputMap inputMap = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = root.getActionMap();

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_N, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "newChat");
        actionMap.put("newChat", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                chatManager.createNewSession();
            }
        });

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_L, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), "clearChat");
        actionMap.put("clearChat", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                chatManager.clearCurrentConversation();
            }
        });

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
                themeToggleButton.setText("Light theme");
            } else {
                UIManager.setLookAndFeel(new FlatLightLaf());
                themeToggleButton.setText("Dark theme");
            }
            UITheme.applyTheme(isDarkTheme);
            getContentPane().removeAll();
            initUI();
            registerKeyboardShortcuts();
            refreshSessionsList(chatManager.getAllSessions());
            renderCurrentSessionMessages(chatManager.getCurrentSession());
            updateProviderStatus(chatManager.getAiService());
            revalidate();
            repaint();
        } catch (Exception e) {
            isDarkTheme = !isDarkTheme;
            UITheme.applyTheme(isDarkTheme);
            JOptionPane.showMessageDialog(this, "Unable to switch theme: " + e.getMessage(),
                    "Theme Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void renderCurrentSessionMessages(ChatSession session) {
        renderedTranscriptWidth = transcriptWidth();
        messagesContainer.removeAll();
        if (session != null) {
            String title = session.getTitle();
            currentTitleLabel.setText(title.length() > 48 ? title.substring(0, 45) + "…" : title);
            currentTitleLabel.setToolTipText(title);
            if (session.isEmpty()) {
                messagesContainer.add(createWelcomeScreen());
            } else {
                for (ChatMessage msg : session.getMessages()) {
                    messagesContainer.add(new MessageBubblePanel(msg, isDarkTheme, renderedTranscriptWidth));
                }
            }
        } else {
            currentTitleLabel.setText("No Conversation Selected");
        }
        messagesContainer.revalidate();
        messagesContainer.repaint();
        scrollToBottom();
    }

    private void appendMessage(ChatMessage msg) {
        ChatSession current = chatManager.getCurrentSession();
        // If this was the first message in an empty session, replace the welcome screen
        if (current != null && current.getMessageCount() <= 1) {
            renderCurrentSessionMessages(current);
            return;
        }

        messagesContainer.add(new MessageBubblePanel(msg, isDarkTheme, renderedTranscriptWidth));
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
        allSessions = sessions == null ? List.of() : List.copyOf(sessions);
        filterSessions();
    }

    private void filterSessions() {
        if (sessionListModel == null) return;
        String query = conversationSearchField == null
                ? ""
                : conversationSearchField.getText().trim().toLowerCase();
        sessionListModel.clear();
        for (ChatSession s : allSessions) {
            if (query.isBlank() || s.getTitle().toLowerCase().contains(query)) {
                sessionListModel.addElement(s);
            }
        }
        if (chatManager.getCurrentSession() != null) {
            sessionList.setSelectedValue(chatManager.getCurrentSession(), true);
        }
    }

    private void updateProviderStatus(AIService service) {
        if (service == null) return;
        if (service.getConfig().isLocal()) {
            providerStatusLabel.setText("Local · " + service.getConfig().getModel());
            providerStatusLabel.setForeground(UITheme.TEXT_SECONDARY);
        } else if (service.isConfigured()) {
            String name = service.getConfig().getProviderType().getDisplayName();
            providerStatusLabel.setText("Connected · " + name);
            providerStatusLabel.setForeground(UITheme.COLOR_SUCCESS);
        } else {
            providerStatusLabel.setText("Offline · " + service.getConfig().getProviderType().getDisplayName());
            providerStatusLabel.setForeground(UITheme.COLOR_WARNING);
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
                inputArea.setEnabled(false);
            } else {
                typingIndicator.stopAnimation();
                updateSendButton();
                sendButton.setText("Send");
                clearButton.setEnabled(true);
                inputArea.setEnabled(true);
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
