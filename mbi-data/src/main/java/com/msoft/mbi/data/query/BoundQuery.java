package com.msoft.mbi.data.query;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/** No diagnostic string includes parameter values. */
public final class BoundQuery {
    private final String sql;
    private final List<Object> parameters;
    public BoundQuery(String sql, List<Object> parameters) {
        if (SqlPlaceholders.count(sql) != parameters.size()) throw new IllegalArgumentException("Reporting placeholder count mismatch");
        this.sql = sql; this.parameters = List.copyOf(parameters);
    }
    public String sql() { return sql; }
    public List<Object> parameters() { return parameters; }
    public void bind(PreparedStatement statement) throws SQLException {
        for (int i = 0; i < parameters.size(); i++) {
            Object value = parameters.get(i);
            if (value instanceof String text) statement.setString(i + 1,text);
            else if (value instanceof BigDecimal number) statement.setBigDecimal(i + 1,number);
            else if (value instanceof java.sql.Date date) statement.setDate(i + 1,date);
            else throw new IllegalArgumentException("Unsupported reporting parameter type");
        }
    }
}
