package com.msoft.mbi.data.query;

final class SqlPlaceholders {
    private SqlPlaceholders() { }
    static int count(String sql) {
        int count = 0;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (c == '\'' || c == '"' || c == '`' || c == '[') {
                char end = c == '[' ? ']' : c;
                boolean closed = false;
                for (i++; i < sql.length(); i++) {
                    if (sql.charAt(i) == '\\') { i++; continue; }
                    if (sql.charAt(i) == end) {
                        if (i + 1 < sql.length() && sql.charAt(i + 1) == end) { i++; continue; }
                        closed = true; break;
                    }
                }
                if (!closed) throw new IllegalArgumentException("Unterminated SQL quote");
            } else if (c == '?') count++;
        }
        return count;
    }
}
