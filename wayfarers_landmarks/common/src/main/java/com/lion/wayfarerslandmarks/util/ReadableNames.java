package com.lion.wayfarerslandmarks.util;

public final class ReadableNames {
    private ReadableNames() {}

    public static String titleCase(String snakeCasePath) {
        String[] parts = snakeCasePath.replace('/', '_').split("_");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (builder.length() > 0) builder.append(' ');
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return builder.toString();
    }
}
