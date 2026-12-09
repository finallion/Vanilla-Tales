package com.lion.wayfarerslandmarks.util;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ReadableNames {
    private static final Set<String> SIZE_WORDS = Set.of("small", "medium", "large", "big", "tiny");

    private ReadableNames() {}

    public static String titleCase(String snakeCasePath) {
        String[] parts = snakeCasePath.replace('/', '_').split("_");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }

            if (builder.length() > 0) {
                builder.append(' ');
            }

            builder.append(capitalize(part));
        }
        return builder.toString();
    }

    /// Moves the leading noun of a modded structure id behind its modifiers, after any size word.
    public static String structureTitleCase(String snakeCasePath) {
        List<String> words = new ArrayList<>();
        for (String part : snakeCasePath.replace('/', '_').split("_")) {
            if (!part.isEmpty()) {
                words.add(part);
            }
        }

        if (words.size() < 2) {
            return titleCase(snakeCasePath);
        }

        StringBuilder builder = new StringBuilder();
        int nounIndex = 0;

        if (SIZE_WORDS.contains(words.get(0).toLowerCase(Locale.ROOT))) {
            builder.append(capitalize(words.get(0)));
            nounIndex = 1;
        }

        if (nounIndex >= words.size()) {
            return builder.toString();
        }

        String noun = words.get(nounIndex);
        for (int i = nounIndex + 1; i < words.size(); i++) {
            if (builder.length() > 0) {
                builder.append(' ');
            }

            builder.append(capitalize(words.get(i)));
        }

        if (builder.length() > 0) {
            builder.append(' ');
        }

        builder.append(capitalize(noun));
        return builder.toString();
    }

    private static String capitalize(String part) {
        return Character.toUpperCase(part.charAt(0)) + part.substring(1);
    }
}
