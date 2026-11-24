package com.intellichat.ui;

import com.intellichat.model.ChatMessage;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** A width-constrained conversation row with a compact user bubble and readable assistant text. */
public class MessageBubblePanel extends JPanel {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("hh:mm a")
            .withZone(ZoneId.systemDefault());

    private final ChatMessage message;
    private final boolean isDark;

    public MessageBubblePanel(ChatMessage message, boolean isDark) {
        this(message, isDark, 720);
    }

    public MessageBubblePanel(ChatMessage message, boolean isDark, int transcriptWidth) {
        this.message = message;
        this.isDark = isDark;
        buildComponent(Math.max(320, transcriptWidth));
    }

    private void buildComponent(int transcriptWidth) {
        boolean isUser = message.isUser();
        int rowWidth = transcriptWidth;
        int bubbleWidth = isUser ? Math.min(rowWidth, Math.max(280, (int) (rowWidth * 0.76))) : rowWidth;
        int horizontalPadding = isUser ? 16 : 0;
        int textWidth = Math.max(240, bubbleWidth - horizontalPadding * 2);

        setLayout(new FlowLayout(isUser ? FlowLayout.RIGHT : FlowLayout.LEFT, 0, 0));
        setOpaque(false);
        setBorder(new EmptyBorder(10, 0, 10, 0));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        JPanel messageContent = new JPanel(new BorderLayout(0, 8));
        messageContent.setOpaque(isUser);
        messageContent.setBackground(UITheme.USER_BUBBLE_BG);
        messageContent.setBorder(isUser
                ? new CompoundBorder(
                        new LineBorder(UITheme.USER_BUBBLE_BORDER, 1, true),
                        new EmptyBorder(10, horizontalPadding, 10, horizontalPadding))
                : new EmptyBorder(2, 0, 2, 0));

        JPanel header = new JPanel(new BorderLayout(8, 0));
        header.setOpaque(false);

        JLabel sender = new JLabel(isUser ? "You" : message.isAssistant() ? "IntelliChat" : "System");
        sender.setFont(UITheme.FONT_BODY_BOLD);
        sender.setForeground(isUser ? UITheme.TEXT_ACCENT : UITheme.TEXT_PRIMARY);
        header.add(sender, BorderLayout.WEST);

        JPanel metadata = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        metadata.setOpaque(false);
        JLabel time = new JLabel(TIME_FORMATTER.format(message.getTimestamp()));
        time.setFont(UITheme.FONT_SMALL);
        time.setForeground(UITheme.TEXT_MUTED);
        metadata.add(time);

        if (message.isAssistant()) {
            JButton copy = new JButton("Copy");
            copy.setToolTipText("Copy response");
            copy.setMargin(new Insets(1, 4, 1, 4));
            copy.setFocusable(false);
            copy.setContentAreaFilled(false);
            copy.setBorderPainted(false);
            copy.setFont(UITheme.FONT_SMALL);
            copy.setForeground(UITheme.TEXT_MUTED);
            copy.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            copy.addActionListener(e -> {
                Toolkit.getDefaultToolkit().getSystemClipboard()
                        .setContents(new StringSelection(message.getContent()), null);
                copy.setText("Copied");
                Timer timer = new Timer(1200, event -> copy.setText("Copy"));
                timer.setRepeats(false);
                timer.start();
            });
            metadata.add(copy);
        }
        header.add(metadata, BorderLayout.EAST);
        messageContent.add(header, BorderLayout.NORTH);

        JEditorPane text = new JEditorPane();
        text.setContentType("text/html");
        text.setEditable(false);
        text.setOpaque(false);
        text.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        text.setFont(UITheme.FONT_BODY);
        text.setText(MarkdownRenderer.toHtml(message.getContent(), isDark));
        text.setCaretPosition(0);
        text.setSize(new Dimension(textWidth, 10000));
        int contentHeight = Math.max(28, text.getPreferredSize().height + 4);
        text.setPreferredSize(new Dimension(textWidth, contentHeight));
        text.setMinimumSize(new Dimension(textWidth, contentHeight));
        messageContent.add(text, BorderLayout.CENTER);

        Dimension preferred = messageContent.getPreferredSize();
        messageContent.setPreferredSize(new Dimension(bubbleWidth, preferred.height));
        setPreferredSize(new Dimension(rowWidth, preferred.height + 20));
        add(messageContent);
    }

    public ChatMessage getMessage() {
        return message;
    }
}
