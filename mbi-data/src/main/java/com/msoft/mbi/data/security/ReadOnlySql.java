package com.msoft.mbi.data.security;

import java.util.Locale;
import java.util.Set;

/** Defense in depth for administrator-authored reporting SQL, not a SQL sandbox. */
public final class ReadOnlySql {
    private static final Set<String> FORBIDDEN = Set.of("INSERT", "UPDATE", "DELETE", "MERGE", "REPLACE",
            "DROP", "ALTER", "CREATE", "TRUNCATE", "GRANT", "REVOKE", "CALL", "EXEC", "EXECUTE",
            "INTO", "OUTFILE", "DUMPFILE", "LOAD_FILE", "SLEEP", "BENCHMARK", "PG_SLEEP", "DBLINK",
            "OPENROWSET", "OPENDATASOURCE", "LOCK", "UNLOCK", "SET", "COPY", "DO", "SHUTDOWN");
    private ReadOnlySql() { }

    public static void validate(String sql) {
        if (sql == null || sql.isBlank()) throw new IllegalArgumentException("A reporting SELECT is required");
        StringBuilder tokens = new StringBuilder();
        for (int i = 0; i < sql.length(); i++) {
            char current = sql.charAt(i);
            if (current == '\'' || current == '"' || current == '[' || current == '`') {
                char closing = current == '[' ? ']' : current;
                boolean closed = false;
                for (i++; i < sql.length(); i++) {
                    if (sql.charAt(i) == '\\') { i++; continue; }
                    if (sql.charAt(i) == closing) {
                        if (i + 1 < sql.length() && sql.charAt(i + 1) == closing) { i++; continue; }
                        closed = true; break;
                    }
                }
                if (!closed) throw new IllegalArgumentException("Unterminated SQL quote");
                tokens.append(' ');
            } else {
                if (current == ';' || current == '#' || current == '\0'
                        || (i + 1 < sql.length() && (sql.startsWith("--", i) || sql.startsWith("/*", i)))) {
                    throw new IllegalArgumentException("SQL comments and multiple statements are not allowed");
                }
                tokens.append(current);
            }
        }
        String[] words = tokens.toString().toUpperCase(Locale.ROOT).trim().split("[^A-Z0-9_]+");
        if (words.length == 0 || !(words[0].equals("SELECT") || words[0].equals("WITH"))) {
            throw new IllegalArgumentException("Only reporting SELECT statements are allowed");
        }
        for (String word : words) {
            if (FORBIDDEN.contains(word) || word.startsWith("XP_"))
                throw new IllegalArgumentException("Unsafe reporting SQL operation");
        }
    }
}
