package com.kidsklub.catalog.service;

import com.kidsklub.catalog.config.ContentProperties;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class FranchiseBlocklist {

    private final ContentProperties contentProperties;

    public FranchiseBlocklist(ContentProperties contentProperties) {
        this.contentProperties = contentProperties;
    }

    public void assertAllowed(String title, String description, Iterable<String> keywords) {
        String combined = combine(title, description, keywords);
        for (String term : terms()) {
            if (term.isBlank()) {
                continue;
            }
            if (matchesWordBoundary(combined, term)) {
                throw new IllegalArgumentException(
                        "Title or text matches blocked franchise term: " + term);
            }
        }
    }

    public boolean isBlocked(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String lower = text.toLowerCase(Locale.ROOT);
        for (String term : terms()) {
            if (!term.isBlank() && matchesWordBoundary(lower, term)) {
                return true;
            }
        }
        return false;
    }

    private List<String> terms() {
        return contentProperties.getBlockedTerms();
    }

    private static String combine(String title, String description, Iterable<String> keywords) {
        StringBuilder sb = new StringBuilder();
        if (title != null) {
            sb.append(title).append(' ');
        }
        if (description != null) {
            sb.append(description).append(' ');
        }
        if (keywords != null) {
            for (String keyword : keywords) {
                if (keyword != null) {
                    sb.append(keyword).append(' ');
                }
            }
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    static boolean matchesWordBoundary(String haystackLower, String term) {
        String escaped = Pattern.quote(term.trim().toLowerCase(Locale.ROOT));
        Pattern pattern = Pattern.compile("(^|[^a-z0-9])" + escaped + "([^a-z0-9]|$)");
        return pattern.matcher(haystackLower).find();
    }
}