package com.intellichat.ui;

import com.intellichat.model.ChatSession;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Custom ListCellRenderer for rendering conversation sessions in the sidebar.
 * Displays title, message count badge, and relative or formatted timestamp.
 */
public class SessionListRenderer extends JPanel implements ListCellRenderer<ChatSession> {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("MMM d, hh:mm a")
            .withZone(ZoneId.systemDefault());

    private final JLabel titleLabel;
    private final JLabel detailLabel;
    private final boolean isDark;

    public SessionListRenderer(boolean isDark) {
        this.isDark = isDark;
        setLayout(new BorderLayout(6, 2));
        setBorder(new EmptyBorder(8, 10, 8, 10));
        setOpaque(true);

        titleLabel = new JLabel();
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 12f));

        detailLabel = new JLabel();
        detailLabel.setFont(detailLabel.getFont().deriveFont(Font.PLAIN, 10f));
        detailLabel.setForeground(Color.GRAY);

        add(titleLabel, BorderLayout.CENTER);
        add(detailLabel, BorderLayout.SOUTH);
    }

    @Override
    public Component getListCellRendererComponent(
            JList<? extends ChatSession> list,
            ChatSession session,
            int index,
            boolean isSelected,
            boolean cellHasFocus
    ) {
        if (session != null) {
            titleLabel.setText("💬 " + session.getTitle());
            String timeStr = (session.getUpdatedAt() != null)
                    ? TIME_FORMATTER.format(session.getUpdatedAt())
                    : "New";
            detailLabel.setText(session.getMessageCount() + " messages • " + timeStr);
        } else {
            titleLabel.setText("");
            detailLabel.setText("");
        }

        if (isSelected) {
            setBackground(isDark ? new Color(45, 60, 85) : new Color(215, 230, 255));
            titleLabel.setForeground(isDark ? Color.WHITE : new Color(10, 30, 80));
            detailLabel.setForeground(isDark ? new Color(180, 200, 220) : new Color(80, 100, 140));
        } else {
            setBackground(isDark ? new Color(30, 33, 40) : Color.WHITE);
            titleLabel.setForeground(isDark ? new Color(220, 225, 230) : Color.BLACK);
            detailLabel.setForeground(Color.GRAY);
        }

        return this;
    }
}
