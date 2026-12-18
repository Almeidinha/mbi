package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.connection.ConnectionManager;
import com.msoft.mbi.data.repositories.BIAnalysisFieldRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.FieldValuesService;
import com.msoft.mbi.model.BIAnalysisFieldEntity;
import com.msoft.mbi.model.BIIndEntity;
import com.msoft.mbi.model.BiAnalysisFieldId;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class FieldValuesServiceImpl implements FieldValuesService {

    /** Only plain identifiers may reach the SQL; everything comes from stored config anyway. */
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9_$]+");
    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 200;

    private final AccessPolicy access;
    private final BIAnalysisFieldRepository fieldRepository;
    private final ConnectionManager connections;

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public List<String> findDistinctValues(int analysisId, int fieldId, String search, Integer limit) {
        BIIndEntity analysis = access.requireIndicator(analysisId, false);

        BIAnalysisFieldEntity field = fieldRepository.findById(
                        BiAnalysisFieldId.builder().indicatorId(analysisId).fieldId(fieldId).build())
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException(
                        "Analysis field not found: indicator " + analysisId + ", field " + fieldId));

        String table = field.getTableNickname();
        String column = field.getName();
        if (table == null || !IDENTIFIER.matcher(table).matches()
                || column == null || !IDENTIFIER.matcher(column).matches()) {
            throw new IllegalArgumentException("Invalid field identifier");
        }

        String fromClause = analysis.getBiFromClause() == null ? null : analysis.getBiFromClause().getSqlText();
        if (fromClause == null || fromClause.isBlank()) {
            return List.of();
        }
        String from = fromClause.trim().replaceFirst("(?i)^FROM\\s+", "");

        int safeLimit = limit == null ? DEFAULT_LIMIT : Math.max(1, Math.min(MAX_LIMIT, limit));
        String qualified = table + "." + column;

        StringBuilder sql = new StringBuilder("SELECT DISTINCT ")
                .append(qualified)
                .append(" FROM ").append(from)
                .append(" WHERE ").append(qualified).append(" IS NOT NULL");

        List<Object> params = new ArrayList<>();
        if (search != null && !search.isBlank()) {
            sql.append(" AND ").append(qualified).append(" LIKE ?");
            params.add("%" + escapeLike(search.trim()) + "%");
        }
        // The row cap is applied on the ResultSet (JDBC), not in SQL, so the
        // query works across the supported databases (SQL Server has no LIMIT).
        sql.append(" ORDER BY 1");

        JdbcTemplate jdbc = connections.getNewConnection(analysis.getConnectionId());
        return jdbc.query(sql.toString(), (rs) -> {
            List<String> values = new ArrayList<>();
            while (rs.next() && values.size() < safeLimit) {
                String value = rs.getString(1);
                if (value != null) {
                    values.add(value);
                }
            }
            return values;
        }, params.toArray());
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
