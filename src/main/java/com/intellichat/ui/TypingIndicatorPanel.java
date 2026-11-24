package com.intellichat.ui;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;

/**
 * Animated visual typing indicator displayed while awaiting an AI response.
 * Uses a restrained dark charcoal pill container with animated dots and a subtle bar.
 */
public class TypingIndicatorPanel extends JPanel {

    private final JLabel label;
    private final JProgressBar progressBar;
    private final Timer dotTimer;
    private int dotCount = 0;

    public TypingIndicatorPanel(boolean isDark) {
        setLayout(new FlowLayout(FlowLayout.LEFT, 16, 6));
        setOpaque(false);
        setBorder(new EmptyBorder(4, 16, 8, 16));

        // Pill card container
        JPanel pillCard = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        pillCard.setBackground(UITheme.ASSISTANT_BUBBLE_BG);
        pillCard.setBorder(new CompoundBorder(
                new LineBorder(UITheme.ASSISTANT_BUBBLE_BORDER, 1, true),
                new EmptyBorder(4, 10, 4, 12)
        ));

        label = new JLabel("IntelliChat is responding");
        label.setFont(UITheme.FONT_SMALL);
        label.setForeground(UITheme.TEXT_SECONDARY);
        pillCard.add(label);

        progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setPreferredSize(new Dimension(50, 3));
        progressBar.setForeground(UITheme.ACCENT_PRIMARY);
        progressBar.setBackground(UITheme.BG_INPUT);
        progressBar.setBorder(null);
        pillCard.add(progressBar);

        add(pillCard);

        // Animated dots show that generation is still in progress.
        dotTimer = new Timer(350, e -> {
            dotCount = (dotCount + 1) % 4;
            label.setText("IntelliChat is responding" + ".".repeat(dotCount));
        });

        setVisible(false);
    }

    public void startAnimation() {
        dotCount = 0;
        label.setText("IntelliChat is responding");
        dotTimer.start();
        setVisible(true);
    }

    public void stopAnimation() {
        dotTimer.stop();
        setVisible(false);
    }
}
