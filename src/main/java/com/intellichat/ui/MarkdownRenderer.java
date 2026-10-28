package com.intellichat.ui;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility to convert basic Markdown syntax into safe, clean HTML suitable for
 * Swing's HTMLEditorKit rendering.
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
     *
     * @param markdown Raw markdown/plain text
     * @param isDark   Whether the current UI theme is dark
     * @return HTML string
     */
    public static String toHtml(String markdown, boolean isDark) {
        if (markdown == null || markdown.isBlank()) {
            return "<html><body></body></html>";
        }

        String text = escapeHtmlBasic(markdown);

        // Process code blocks first to protect code content
        Matcher codeBlockMatcher = CODE_BLOCK_PATTERN.matcher(text);
        StringBuilder sb = new StringBuilder();
        String codeBg = isDark ? "#282c34" : "#f1f3f5";
        String codeColor = isDark ? "#abb2bf" : "#24292e";
        String codeBorder = isDark ? "#3e4451" : "#d0d7de";

        while (codeBlockMatcher.find()) {
            String lang = codeBlockMatcher.group(1);
            String code = codeBlockMatcher.group(2).trim();
            String replacement = String.format(
                    "<div style='background-color:%s; color:%s; border:1px solid %s; padding:8px; margin:6px 0; border-radius:5px; font-family:monospace; font-size:12px;'><pre style='margin:0;'>%s</pre></div>",
                    codeBg, codeColor, codeBorder, code
            );
            codeBlockMatcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        codeBlockMatcher.appendTail(sb);
        text = sb.toString();

        // Headers
        text = HEADER_1_PATTERN.matcher(text).replaceAll("<h2 style='margin:4px 0;'>$1</h2>");
        text = HEADER_2_PATTERN.matcher(text).replaceAll("<h3 style='margin:3px 0;'>$1</h3>");
        text = HEADER_3_PATTERN.matcher(text).replaceAll("<h4 style='margin:2px 0;'>$1</h4>");

        // Blockquotes
        String quoteBorder = isDark ? "#61afef" : "#0366d6";
        String quoteBg = isDark ? "#21252b" : "#f6f8fa";
        text = BLOCKQUOTE_PATTERN.matcher(text).replaceAll(
                "<div style='border-left: 3px solid " + quoteBorder + "; padding-left: 8px; margin: 4px 0; background-color:" + quoteBg + "; font-style: italic;'>$1</div>"
        );

        // Bold and Italic
        text = BOLD_PATTERN.matcher(text).replaceAll("<b>$1</b>");
        text = ITALIC_PATTERN.matcher(text).replaceAll("<i>$1</i>");

        // Inline Code
        text = INLINE_CODE_PATTERN.matcher(text).replaceAll(
                "<code style='background-color:" + codeBg + "; color:" + codeColor + "; padding:1px 4px; font-family:monospace; font-size:12px;'>$1</code>"
        );

        // List items
        text = LIST_ITEM_PATTERN.matcher(text).replaceAll("&#8226; $1<br/>");

        // Convert remaining single newlines to <br/> (unless already inside tags)
        text = text.replaceAll("(?<!(</div>|>))\n", "<br/>");

        String textColor = isDark ? "#e6edf3" : "#1f2328";
        return "<html><body style='font-family:Sans-Serif; font-size:13px; color:" + textColor + "; margin:0; padding:0;'>"
                + text + "</body></html>";
    }

    private static String escapeHtmlBasic(String input) {
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }
}
