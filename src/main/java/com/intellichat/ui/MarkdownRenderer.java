package com.intellichat.ui;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Converts Markdown syntax into safe, clean HTML for Swing's HTMLEditorKit.
 * Uses centralized UITheme colors for dark charcoal contrast and syntax clarity.
 */
public final class MarkdownRenderer {

    private static final Pattern CODE_BLOCK_PATTERN = Pattern.compile("```([a-zA-Z0-9_-]*)\\n?(.*?)```", Pattern.DOTALL);
    private static final Pattern INLINE_CODE_PATTERN = Pattern.compile("`([^`]+)`");
    private static final Pattern BOLD_PATTERN = Pattern.compile("\\*\\*([^*]+)\\*\\*");
    private static final Pattern ITALIC_PATTERN = Pattern.compile("(?<!\\*)\\*([^*]+)\\*(?!\\*)");
    private static final Pattern HEADER_3_PATTERN = Pattern.compile("^###\\s+(.+)$", Pattern.MULTILINE);
    private static final Pattern HEADER_2_PATTERN = Pattern.compile("^##\\s+(.+)$", Pattern.MULTILINE);
    private static final Pattern HEADER_1_PATTERN = Pattern.compile("^#\\s+(.+)$", Pattern.MULTILINE);
    private static final Pattern LIST_ITEM_PATTERN = Pattern.compile("^[*-]\\s+(.+)$", Pattern.MULTILINE);
    private static final Pattern BLOCKQUOTE_PATTERN = Pattern.compile("^>\\s+(.+)$", Pattern.MULTILINE);

    private MarkdownRenderer() {
        // Utility class
    }

    /**
     * Converts raw text containing markdown into styled HTML for Swing JEditorPane.
     */
    public static String toHtml(String markdown, boolean isDark) {
        if (markdown == null || markdown.isBlank()) {
            return "<html><body></body></html>";
        }

        String text = escapeHtmlBasic(markdown);

        // Code block styling
        Matcher codeBlockMatcher = CODE_BLOCK_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder();
        String codeBg = isDark ? "#1A1B20" : "#F4F5F7";
        String codeColor = isDark ? "#E2E5EB" : "#24292E";
        String codeBorder = isDark ? "#30333B" : "#D0D7DE";

        while (codeBlockMatcher.find()) {
            String code = codeBlockMatcher.group(2).trim();
            String replacement = String.format(
                    "<div style='background-color:%s; color:%s; border:1px solid %s; padding:10px 12px; margin:8px 0; border-radius:6px; font-family:monospace; font-size:12px;'><pre style='margin:0;'>%s</pre></div>",
                    codeBg, codeColor, codeBorder, code
            );
            codeBlockMatcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        codeBlockMatcher.appendTail(sb);
        text = sb.toString();

        // Headers
        text = HEADER_1_PATTERN.matcher(text).replaceAll("<h2 style='margin:6px 0 4px 0; color:#FFFFFF;'>$1</h2>");
        text = HEADER_2_PATTERN.matcher(text).replaceAll("<h3 style='margin:5px 0 3px 0; color:#F0F2F5;'>$1</h3>");
        text = HEADER_3_PATTERN.matcher(text).replaceAll("<h4 style='margin:4px 0 2px 0; color:#E4E7EB;'>$1</h4>");

        // Blockquotes
        String quoteBorder = isDark ? "#4F6BFF" : "#0366D6";
        String quoteBg = isDark ? "#1D2233" : "#F6F8FA";
        text = BLOCKQUOTE_PATTERN.matcher(text).replaceAll(
                "<div style='border-left: 3px solid " + quoteBorder + "; padding-left: 10px; margin: 6px 0; background-color:" + quoteBg + "; font-style: italic;'>$1</div>"
        );

        // Bold and Italic
        text = BOLD_PATTERN.matcher(text).replaceAll("<b>$1</b>");
        text = ITALIC_PATTERN.matcher(text).replaceAll("<i>$1</i>");

        // Inline Code
        String inlineBg = isDark ? "#1C1E23" : "#EAECEF";
        String inlineColor = isDark ? "#99ADFF" : "#0969DA";
        text = INLINE_CODE_PATTERN.matcher(text).replaceAll(
                "<code style='background-color:" + inlineBg + "; color:" + inlineColor + "; padding:2px 5px; font-family:monospace; font-size:12px; border-radius:3px;'>$1</code>"
        );

        // List items
        text = LIST_ITEM_PATTERN.matcher(text).replaceAll("&#8226;&nbsp;&nbsp;$1<br/>");

        // Convert remaining single newlines to <br/> (unless already inside tags)
        text = text.replaceAll("(?<!(</div>|>))\n", "<br/>");

        String textColor = isDark ? "#F2F3F5" : "#1F2328";
        return "<html><body style='font-family:Sans-Serif; font-size:14px; line-height:1.55; color:" + textColor + "; margin:0; padding:0;'>"
                + text + "</body></html>";
    }

    private static String escapeHtmlBasic(String input) {
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
