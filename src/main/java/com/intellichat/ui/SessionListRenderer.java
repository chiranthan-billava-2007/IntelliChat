package com.intellichat.ui;

import com.intellichat.model.ChatSession;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Polished ListCellRenderer for rendering conversation sessions in the sidebar.
 * Adheres to UITheme dark charcoal styling with distinct selected states,
 * clear typography, and formatted metadata.
 */
public class SessionListRenderer extends JPanel implements ListCellRenderer<ChatSession> {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("MMM d, hh:mm a")
            .withZone(ZoneId.systemDefault());

    private final JLabel iconLabel;
    private final JLabel titleLabel;
    private final JLabel detailLabel;
    private final JPanel textPanel;

    public SessionListRenderer(boolean isDark) {
        setLayout(new BorderLayout(8, 0));
        setOpaque(true);
        setBorder(new EmptyBorder(6, 8, 6, 8));

        iconLabel = new JLabel("•");
        iconLabel.setFont(UITheme.FONT_BODY);
        iconLabel.setVerticalAlignment(SwingConstants.TOP);
        iconLabel.setBorder(new EmptyBorder(2, 0, 0, 0));

        textPanel = new JPanel(new GridLayout(2, 1, 0, 2));
        textPanel.setOpaque(false);

        titleLabel = new JLabel();
        titleLabel.setFont(UITheme.FONT_BODY_BOLD);

        detailLabel = new JLabel();
        detailLabel.setFont(UITheme.FONT_SMALL);

        textPanel.add(titleLabel);
        textPanel.add(detailLabel);

        add(iconLabel, BorderLayout.WEST);
        add(textPanel, BorderLayout.CENTER);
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
            titleLabel.setText(session.getTitle());
            String timeStr = (session.getUpdatedAt() != null)
                    ? TIME_FORMATTER.format(session.getUpdatedAt())
                    : "New";
            detailLabel.setText(session.getMessageCount() + " messages  ·  " + timeStr);
        } else {
            titleLabel.setText("");
            detailLabel.setText("");
        }

        if (isSelected) {
            setBackground(UITheme.BG_ACTIVE);
            titleLabel.setForeground(UITheme.TEXT_PRIMARY);
            detailLabel.setForeground(UITheme.TEXT_ACCENT);
            iconLabel.setForeground(UITheme.ACCENT_PRIMARY);
            setBorder(new CompoundBorder(
                    new EmptyBorder(3, 4, 3, 4),
                    new CompoundBorder(
                            new LineBorder(UITheme.ACCENT_MUTED_BORDER, 1, true),
                            new EmptyBorder(4, 6, 4, 6)
                    )
            ));
        } else {
            setBackground(UITheme.BG_SIDEBAR);
            titleLabel.setForeground(UITheme.TEXT_SECONDARY);
            detailLabel.setForeground(UITheme.TEXT_MUTED);
            iconLabel.setForeground(UITheme.TEXT_MUTED);
            setBorder(new CompoundBorder(
                    new EmptyBorder(3, 4, 3, 4),
                    new EmptyBorder(5, 7, 5, 7)
            ));
        }

        return this;
    }
}
