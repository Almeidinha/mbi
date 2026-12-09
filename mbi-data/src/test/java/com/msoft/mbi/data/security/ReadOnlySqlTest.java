package com.msoft.mbi.data.security;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
class ReadOnlySqlTest {
    @ParameterizedTest @ValueSource(strings={"SELECT id, SUM(amount) FROM sales GROUP BY id", "WITH totals AS (SELECT 1 AS n) SELECT n FROM totals", "SELECT 'update; -- text', [order], `update` FROM sales"})
    void permitsReportingQueries(String sql) { assertDoesNotThrow(() -> ReadOnlySql.validate(sql)); }
    @ParameterizedTest @ValueSource(strings={"DELETE FROM sales", "SELECT 1; DELETE FROM sales", "SELECT 1 -- comment", "SELECT /* comment */ 1", "SELECT 1 INTO OUTFILE '/tmp/x'", "WITH x AS (SELECT 1) DELETE FROM sales", "SELECT SLEEP(100)", "SELECT LOAD_FILE('/etc/passwd')", "SELECT 'unterminated"})
    void rejectsWritesAndEscapeHatches(String sql) { assertThrows(IllegalArgumentException.class, () -> ReadOnlySql.validate(sql)); }
}
