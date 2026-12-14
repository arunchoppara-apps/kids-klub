package com.kidsklub.shared.text;

import java.util.Locale;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public final class SlugGenerator {

    private static final Pattern NON_SLUG = Pattern.compile("[^a-z0-9]+");
    private static final Pattern MULTI_HYPHEN = Pattern.compile("-{2,}");

    private SlugGenerator() {}

    public static String fromName(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String slug = name.toLowerCase(Locale.ROOT).trim();
        slug = NON_SLUG.matcher(slug).replaceAll("-");
        slug = MULTI_HYPHEN.matcher(slug).replaceAll("-");
        slug = slug.replaceAll("^-|-$", "");
        return slug;
    }

    public static String uniqueSlug(String baseSlug, Predicate<String> slugTaken) {
        String candidate = baseSlug;
        int suffix = 2;
        while (slugTaken.test(candidate)) {
            candidate = baseSlug + "-" + suffix++;
        }
        return candidate;
    }
}