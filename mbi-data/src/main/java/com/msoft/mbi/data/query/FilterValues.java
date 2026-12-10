package com.msoft.mbi.data.query;

import java.util.ArrayList;
import java.util.List;

/** Semicolon-separated API values; also accepts quoted SQL lists from legacy saved filters. */
public final class FilterValues {
    private FilterValues() { }
    public static List<String> parse(String value) {
        if (value == null) throw new IllegalArgumentException("Filter value is required");
        return java.util.Arrays.stream(value.split(";",-1)).map(String::trim).toList();
    }
    public static List<String> parseLegacy(String value) {
        if (value == null) throw new IllegalArgumentException("Filter value is required");
        List<String> result = new ArrayList<>();
        String trimmed = value.trim();
        if (!trimmed.startsWith("'")) {
            // Apostrophes/commas in ordinary text are data, not SQL delimiters.
            for (String part : value.split("[;,]", -1)) result.add(part.trim());
            return result;
        }
        int index = 0;
        while (index < trimmed.length()) {
            while (index < trimmed.length() && Character.isWhitespace(trimmed.charAt(index))) index++;
            if (index >= trimmed.length() || trimmed.charAt(index++) != '\'') throw new IllegalArgumentException("Invalid saved filter list");
            StringBuilder item = new StringBuilder();
            boolean closed = false;
            while (index < trimmed.length()) {
                char c = trimmed.charAt(index++);
                if (c == '\\' && index < trimmed.length() && trimmed.charAt(index) == '\\') {
                    item.append('\\'); index++; continue;
                }
                if (c == '\'') {
                    if (index < trimmed.length() && trimmed.charAt(index) == '\'') { item.append('\''); index++; }
                    else { closed = true; break; }
                } else item.append(c);
            }
            if (!closed) throw new IllegalArgumentException("Unterminated saved filter value");
            result.add(item.toString());
            while (index < trimmed.length() && Character.isWhitespace(trimmed.charAt(index))) index++;
            if (index == trimmed.length()) break;
            char delimiter = trimmed.charAt(index++);
            if (delimiter != ',' && delimiter != ';') throw new IllegalArgumentException("Invalid saved filter separator");
            if (index == trimmed.length()) throw new IllegalArgumentException("Missing saved filter value");
        }
        return result;
    }
}
