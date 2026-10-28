package com.intellichat.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Animated visual typing/loading indicator displayed while waiting for an AI response.
 * Demonstrates Swing Timer animation, custom rendering, and responsive GUI feedback.
 */
public class TypingIndicatorPanel extends JPanel {

    private final JLabel label;
    private final JProgressBar progressBar;
    private final Timer dotTimer;
    private int dotCount = 0;

    public TypingIndicatorPanel(boolean isDark) {
        setLayout(new FlowLayout(FlowLayout.LEFT, 12, 6));
        setOpaque(false);
        setBorder(new EmptyBorder(4, 16, 8, 16));

        label = new JLabel("🤖 IntelliChat is thinking");
        label.setFont(label.getFont().deriveFont(Font.ITALIC, 12f));
        label.setForeground(isDark ? new Color(160, 180, 210) : new Color(80, 100, 130));

        progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setPreferredSize(new Dimension(80, 4));
        progressBar.setVisible(true);

        add(label);
        add(progressBar);

        // Animated dots loop: "thinking", "thinking.", "thinking..", "thinking..."
        dotTimer = new Timer(350, e -> {
            dotCount = (dotCount + 1) % 4;
            label.setText("🤖 IntelliChat is thinking" + ".".repeat(dotCount));
        });

        setVisible(false);
    }

    public void startAnimation() {
        dotCount = 0;
        label.setText("🤖 IntelliChat is thinking");
        dotTimer.start();
        setVisible(true);
    }

    public void stopAnimation() {
        dotTimer.stop();
        setVisible(false);
    }
}
