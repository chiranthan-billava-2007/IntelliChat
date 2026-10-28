package com.intellichat.ui;

import com.intellichat.model.ChatMessage;
import com.intellichat.model.MessageRole;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Custom Swing component that renders an individual chat bubble.
 * Demonstrates inheritance (extends JPanel), encapsulation, layout managers,
 * and user-friendly GUI styling.
 */
public class MessageBubblePanel extends JPanel {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a")
            .withZone(ZoneId.systemDefault());

    private final ChatMessage message;
    private final boolean isDark;

    public MessageBubblePanel(ChatMessage message, boolean isDark) {
        this.message = message;
        this.isDark = isDark;
        setLayout(new BorderLayout());
        setOpaque(false);
        setBorder(new EmptyBorder(6, 12, 6, 12));
        buildComponent();
    }

    private void buildComponent() {
        boolean isUser = message.isUser();

        // Outer container for alignment
        JPanel outer = new JPanel(new BorderLayout());
        outer.setOpaque(false);

        // Inner Card Bubble
        JPanel bubbleCard = new JPanel(new BorderLayout(0, 4));
        bubbleCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(getBorderColor(isUser), 1, true),
                new EmptyBorder(10, 14, 10, 14)
        ));
        bubbleCard.setBackground(getBubbleBackground(isUser));

        // Header: Sender Badge + Timestamp + Copy Button
        JPanel headerPanel = new JPanel(new BorderLayout(8, 0));
        headerPanel.setOpaque(false);

        JLabel senderLabel = new JLabel();
        senderLabel.setFont(senderLabel.getFont().deriveFont(Font.BOLD, 12f));
        if (isUser) {
            senderLabel.setText("👤 You");
            senderLabel.setForeground(isDark ? new Color(130, 180, 255) : new Color(15, 80, 175));
        } else if (message.isAssistant()) {
            String styleTag = (message.getStyle() != null) ? " [" + message.getStyle().name() + "]" : "";
            senderLabel.setText("🤖 IntelliChat" + styleTag);
            senderLabel.setForeground(isDark ? new Color(120, 220, 160) : new Color(20, 120, 60));
        } else {
            senderLabel.setText("⚙️ System");
            senderLabel.setForeground(Color.GRAY);
        }

        JPanel headerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        headerRight.setOpaque(false);

        JLabel timeLabel = new JLabel(TIME_FORMATTER.format(message.getTimestamp()));
        timeLabel.setFont(timeLabel.getFont().deriveFont(Font.PLAIN, 11f));
        timeLabel.setForeground(Color.GRAY);
        headerRight.add(timeLabel);

        JButton copyButton = new JButton("📋");
        copyButton.setToolTipText("Copy message to clipboard");
        copyButton.setMargin(new Insets(1, 4, 1, 4));
        copyButton.setFocusable(false);
        copyButton.setFont(copyButton.getFont().deriveFont(10f));
        copyButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        copyButton.addActionListener(e -> {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(message.getContent()), null);
            copyButton.setText("✓");
            Timer timer = new Timer(1500, evt -> copyButton.setText("📋"));
            timer.setRepeats(false);
            timer.start();
        });
        headerRight.add(copyButton);

        headerPanel.add(senderLabel, BorderLayout.WEST);
        headerPanel.add(headerRight, BorderLayout.EAST);
        bubbleCard.add(headerPanel, BorderLayout.NORTH);

        // Content Area: JEditorPane supporting formatted HTML
        JEditorPane contentPane = new JEditorPane();
        contentPane.setContentType("text/html");
        contentPane.setEditable(false);
        contentPane.setOpaque(false);
        contentPane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        contentPane.setText(MarkdownRenderer.toHtml(message.getContent(), isDark));
        contentPane.setCaretPosition(0);

        bubbleCard.add(contentPane, BorderLayout.CENTER);

        // User messages align slightly right; Assistant aligns left
        if (isUser) {
            outer.add(bubbleCard, BorderLayout.EAST);
        } else {
            outer.add(bubbleCard, BorderLayout.CENTER);
        }

        add(outer, BorderLayout.CENTER);
    }

    private Color getBubbleBackground(boolean isUser) {
        if (isDark) {
            return isUser ? new Color(28, 42, 65) : new Color(38, 42, 50);
        } else {
            return isUser ? new Color(235, 243, 255) : new Color(248, 249, 250);
        }
    }

    private Color getBorderColor(boolean isUser) {
        if (isDark) {
            return isUser ? new Color(45, 75, 120) : new Color(55, 60, 70);
        } else {
            return isUser ? new Color(190, 215, 250) : new Color(225, 228, 232);
        }
    }

    public ChatMessage getMessage() {
        return message;
    }
}
