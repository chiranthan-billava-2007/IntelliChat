package com.intellichat.ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Centralized design system constants for IntelliChat.
 * Enforces a cohesive dark charcoal aesthetic with subtle borders,
 * readable typography, consistent spacing, and a single restrained sapphire-indigo accent.
 */
public final class UITheme {

    private UITheme() {
        // Prevent instantiation
    }

    // =========================================================================
    // Dark Charcoal Color Palette
    // =========================================================================
    public static Color BG_WINDOW = new Color(0x16, 0x17, 0x1A);
    public static Color BG_SIDEBAR = new Color(0x1D, 0x1E, 0x22);
    public static Color BG_MAIN_PANEL = new Color(0x1B, 0x1D, 0x21);
    public static Color BG_CARD = new Color(0x23, 0x25, 0x2A);
    public static Color BG_CARD_HOVER = new Color(0x2A, 0x2D, 0x34);
    public static Color BG_COMPOSER = new Color(0x25, 0x28, 0x2E);
    public static Color BG_INPUT = new Color(0x1A, 0x1B, 0x20);
    public static Color BG_HOVER = new Color(0x2E, 0x30, 0x37);
    public static Color BG_ACTIVE = new Color(0x35, 0x38, 0x42);

    // Subtle Borders
    public static Color BORDER_SUBTLE = new Color(0x2D, 0x2F, 0x36);
    public static Color BORDER_MUTED = new Color(0x36, 0x39, 0x42);
    public static Color BORDER_FOCUS = new Color(0x4F, 0x6B, 0xFF);

    // Restrained Sapphire-Indigo Accent
    public static final Color ACCENT_PRIMARY = new Color(0x4F, 0x6B, 0xFF);    // Main accent color
    public static final Color ACCENT_HOVER = new Color(0x61, 0x7B, 0xFF);      // Hover accent
    public static final Color ACCENT_PRESSED = new Color(0x3E, 0x58, 0xE0);    // Pressed accent
    public static final Color ACCENT_MUTED_BG = new Color(0x23, 0x2A, 0x45);   // Subtle accent tint background
    public static final Color ACCENT_MUTED_BORDER = new Color(0x33, 0x42, 0x73);

    // Text Colors
    public static Color TEXT_PRIMARY = new Color(0xF2, 0xF3, 0xF5);
    public static Color TEXT_SECONDARY = new Color(0xB5, 0xBA, 0xC1);
    public static Color TEXT_MUTED = new Color(0x9A, 0xA0, 0xAB);
    public static Color TEXT_ACCENT = new Color(0x99, 0xAD, 0xFF);

    // Message Bubble Palette
    public static Color USER_BUBBLE_BG = new Color(0x22, 0x29, 0x3D);
    public static Color USER_BUBBLE_BORDER = new Color(0x32, 0x3E, 0x61);
    public static Color ASSISTANT_BUBBLE_BG = new Color(0x23, 0x25, 0x2B);
    public static Color ASSISTANT_BUBBLE_BORDER = new Color(0x30, 0x33, 0x3B);

    // Status Colors
    public static final Color COLOR_SUCCESS = new Color(0x57, 0xF2, 0x87);     // Green
    public static final Color COLOR_WARNING = new Color(0xFE, 0xE7, 0x5C);     // Yellow
    public static final Color COLOR_DANGER = new Color(0xED, 0x42, 0x45);      // Red

    /** Applies the custom IntelliChat palette. Must be called on the EDT. */
    public static void applyTheme(boolean dark) {
        if (dark) {
            BG_WINDOW = new Color(0x16, 0x17, 0x1A);
            BG_SIDEBAR = new Color(0x1D, 0x1E, 0x22);
            BG_MAIN_PANEL = new Color(0x1B, 0x1D, 0x21);
            BG_CARD = new Color(0x23, 0x25, 0x2A);
            BG_CARD_HOVER = new Color(0x2A, 0x2D, 0x34);
            BG_COMPOSER = new Color(0x25, 0x28, 0x2E);
            BG_INPUT = new Color(0x1A, 0x1B, 0x20);
            BG_HOVER = new Color(0x2E, 0x30, 0x37);
            BG_ACTIVE = new Color(0x35, 0x38, 0x42);
            BORDER_SUBTLE = new Color(0x2D, 0x2F, 0x36);
            BORDER_MUTED = new Color(0x36, 0x39, 0x42);
            TEXT_PRIMARY = new Color(0xF2, 0xF3, 0xF5);
            TEXT_SECONDARY = new Color(0xB5, 0xBA, 0xC1);
            TEXT_MUTED = new Color(0x9A, 0xA0, 0xAB);
            TEXT_ACCENT = new Color(0x99, 0xAD, 0xFF);
            USER_BUBBLE_BG = new Color(0x22, 0x29, 0x3D);
            USER_BUBBLE_BORDER = new Color(0x32, 0x3E, 0x61);
            ASSISTANT_BUBBLE_BG = new Color(0x23, 0x25, 0x2B);
            ASSISTANT_BUBBLE_BORDER = new Color(0x30, 0x33, 0x3B);
        } else {
            BG_WINDOW = new Color(0xF4, 0xF6, 0xFA);
            BG_SIDEBAR = new Color(0xEA, 0xED, 0xF3);
            BG_MAIN_PANEL = new Color(0xF8, 0xF9, 0xFC);
            BG_CARD = Color.WHITE;
            BG_CARD_HOVER = new Color(0xE7, 0xEB, 0xF3);
            BG_COMPOSER = Color.WHITE;
            BG_INPUT = new Color(0xF7, 0xF8, 0xFB);
            BG_HOVER = new Color(0xE1, 0xE6, 0xF0);
            BG_ACTIVE = new Color(0xD8, 0xE0, 0xF2);
            BORDER_SUBTLE = new Color(0xD8, 0xDD, 0xE7);
            BORDER_MUTED = new Color(0xC5, 0xCC, 0xDA);
            TEXT_PRIMARY = new Color(0x1B, 0x20, 0x2A);
            TEXT_SECONDARY = new Color(0x4D, 0x56, 0x66);
            TEXT_MUTED = new Color(0x6D, 0x76, 0x86);
            TEXT_ACCENT = new Color(0x35, 0x4F, 0xC5);
            USER_BUBBLE_BG = new Color(0xE7, 0xED, 0xFF);
            USER_BUBBLE_BORDER = new Color(0xC7, 0xD4, 0xFA);
            ASSISTANT_BUBBLE_BG = new Color(0xF0, 0xF2, 0xF6);
            ASSISTANT_BUBBLE_BORDER = new Color(0xDB, 0xE0, 0xE8);
        }
    }

    // =========================================================================
    // Typography
    // =========================================================================
    public static final Font FONT_TITLE = new Font(Font.SANS_SERIF, Font.BOLD, 16);
    public static final Font FONT_HEADER = new Font(Font.SANS_SERIF, Font.BOLD, 14);
    public static final Font FONT_BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    public static final Font FONT_BODY_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 14);
    public static final Font FONT_SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    public static final Font FONT_SMALL_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 12);
    public static final Font FONT_CODE = new Font(Font.MONOSPACED, Font.PLAIN, 12);

    // =========================================================================
    // Border and UI Helpers
    // =========================================================================

    public static Border createSubtleBorder() {
        return new LineBorder(BORDER_SUBTLE, 1, true);
    }

    public static Border createCardBorder() {
        return new LineBorder(BORDER_MUTED, 1, true);
    }

    public static Border createPadding(int top, int left, int bottom, int right) {
        return new EmptyBorder(top, left, bottom, right);
    }

    public static Border createPaddedBorder(Border border, int top, int left, int bottom, int right) {
        return new CompoundBorder(border, new EmptyBorder(top, left, bottom, right));
    }

    /**
     * Styles an action button with standard colors and smooth hover/press transitions.
     */
    public static void styleActionButton(JButton button, boolean isPrimary) {
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setOpaque(true);
        button.setFont(FONT_HEADER);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        Color normalBg = isPrimary ? ACCENT_PRIMARY : BG_CARD;
        Color hoverBg = isPrimary ? ACCENT_HOVER : BG_HOVER;
        Color pressedBg = isPrimary ? ACCENT_PRESSED : BG_ACTIVE;
        Color textColor = isPrimary ? Color.WHITE : TEXT_PRIMARY;

        button.setBackground(normalBg);
        button.setForeground(textColor);

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (button.isEnabled()) {
                    button.setBackground(hoverBg);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (button.isEnabled()) {
                    button.setBackground(normalBg);
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (button.isEnabled()) {
                    button.setBackground(pressedBg);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (button.isEnabled()) {
                    button.setBackground(button.getBounds().contains(e.getPoint()) ? hoverBg : normalBg);
                }
            }
        });
    }

    /**
     * Styles a subtle icon/text button with ghost hover state.
     */
    public static void styleGhostButton(JButton button) {
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setForeground(TEXT_SECONDARY);
        button.setFont(FONT_BODY);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (button.isEnabled()) {
                    button.setForeground(TEXT_PRIMARY);
                    button.setOpaque(true);
                    button.setBackground(BG_HOVER);
                    button.repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (button.isEnabled()) {
                    button.setForeground(TEXT_SECONDARY);
                    button.setOpaque(false);
                    button.repaint();
                }
            }
        });
    }
}
