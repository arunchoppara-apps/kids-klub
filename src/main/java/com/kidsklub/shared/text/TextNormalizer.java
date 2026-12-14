package com.kidsklub.shared.text;

import java.util.Locale;
import java.util.regex.Pattern;

/** Normalises topic titles into stable deduplication keys ({@code normalized_key}). */
public final class TextNormalizer {

    private static final int TOPIC_KEY_MAX_LENGTH = 200;

    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9\\s]+");
    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");

    private static final String[] TITLE_PREFIXES = {
        "how to draw",
        "how to",
        "learn to draw",
        "draw a",
        "draw an",
        "draw the",
        "draw",
        "easy"
    };

    private TextNormalizer() {}

    /** @see docs/implementation-prompts/phase-04-dashboard-content.md §5 */
    public static String topicKey(String title) {
        if (title == null || title.isBlank()) {
            return "";
        }
        String normalized = title.toLowerCase(Locale.ROOT).trim();
        normalized = stripLeadingPrefixes(normalized);
        normalized = stripLeadingArticles(normalized);
        normalized = NON_ALPHANUMERIC.matcher(normalized).replaceAll(" ");
        normalized = MULTI_SPACE.matcher(normalized).replaceAll(" ").trim();
        normalized = singulariseLastWord(normalized);
        if (normalized.length() > TOPIC_KEY_MAX_LENGTH) {
            normalized = normalized.substring(0, TOPIC_KEY_MAX_LENGTH).trim();
        }
        return normalized;
    }

    public static String keyword(String raw) {
        if (raw == null) {
            return "";
        }
        String normalized = raw.toLowerCase(Locale.ROOT).trim();
        normalized = NON_ALPHANUMERIC.matcher(normalized).replaceAll(" ");
        return MULTI_SPACE.matcher(normalized).replaceAll(" ").trim();
    }

    private static String stripLeadingPrefixes(String value) {
        String current = value;
        boolean changed;
        do {
            changed = false;
            for (String prefix : TITLE_PREFIXES) {
                if (current.startsWith(prefix + " ")) {
                    current = current.substring(prefix.length()).trim();
                    changed = true;
                    break;
                }
            }
        } while (changed);
        return current;
    }

    private static String stripLeadingArticles(String value) {
        String current = value.trim();
        while (true) {
            if (current.startsWith("a ")) {
                current = current.substring(2).trim();
            } else if (current.startsWith("an ")) {
                current = current.substring(3).trim();
            } else if (current.startsWith("the ")) {
                current = current.substring(4).trim();
            } else {
                break;
            }
        }
        return current;
    }

    private static String singulariseLastWord(String value) {
        if (value.isBlank()) {
            return value;
        }
        String[] parts = value.split(" ");
        String last = parts[parts.length - 1];
        if (last.length() > 3 && last.endsWith("s") && !last.endsWith("ss")) {
            parts[parts.length - 1] = last.substring(0, last.length() - 1);
        }
        return String.join(" ", parts);
    }
}