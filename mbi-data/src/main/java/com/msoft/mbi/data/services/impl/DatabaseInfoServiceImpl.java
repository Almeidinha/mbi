package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.data.DatabaseColumn;
import com.msoft.mbi.data.api.data.DatabaseTable;
import com.msoft.mbi.data.api.data.ForeignKey;
import com.msoft.mbi.data.api.data.PrimaryKey;
import com.msoft.mbi.data.connection.ConnectionManager;
import com.msoft.mbi.data.services.DatabaseInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.*;

@RequiredArgsConstructor
@Service
public class DatabaseInfoServiceImpl implements DatabaseInfoService {

    private final ConnectionManager connectionManager;

    @Override
    public List<DatabaseTable> getTables(String tenantId) {
        return withMetadata(tenantId, metadata -> metadata.getTables(metadata.getConnection().getCatalog(),
                metadata.getConnection().getSchema(), "%", new String[]{"TABLE", "VIEW"}), this::getTablesFromResultSet);
    }

    @Override
    public List<DatabaseColumn> getColumns(String tenantId, String tableName) {
        return withMetadata(tenantId, metadata -> metadata.getColumns(metadata.getConnection().getCatalog(),
                null, tableName, null), this::getColumnsFromResultSet);
    }

    @Override
    public List<PrimaryKey> getPrimaryKeys(String tenantId, String tableName) {
        return withMetadata(tenantId, metadata -> metadata.getPrimaryKeys(metadata.getConnection().getCatalog(),
                null, tableName), this::getPKsFromResultSet);
    }

    @Override
    public List<ForeignKey> getForeignKeys(String tenantId, String tableName) {
        return withMetadata(tenantId, metadata -> metadata.getImportedKeys(metadata.getConnection().getCatalog(),
                null, tableName), this::getFKsFromResultSet);
    }

    @Override
    public List<Map<String, List<DatabaseColumn>>> getColumnsForTables(String tenantId, String[] tableNames) {
        validateTableNames(tableNames);
        if (tableNames.length == 0) return List.of();
        return connectionManager.getNewConnection(tenantId).execute(
                (org.springframework.jdbc.core.ConnectionCallback<List<Map<String, List<DatabaseColumn>>>>) connection -> {
                    DatabaseMetaData metadata = connection.getMetaData();
                    String catalog = connection.getCatalog();
                    List<Map<String, List<DatabaseColumn>>> result = new ArrayList<>(tableNames.length);
                    for (String name : tableNames) {
                        try (ResultSet rows = metadata.getColumns(catalog, null, name, null)) {
                            result.add(Collections.singletonMap(name, getColumnsFromResultSet(rows)));
                        }
                    }
                    return result;
                });
    }

    @Override
    public List<DatabaseTable> getTableDetails(String tenantId, String[] tableNames) {
        validateTableNames(tableNames);
        if (tableNames.length == 0) return List.of();
        return connectionManager.getNewConnection(tenantId).execute(
                (org.springframework.jdbc.core.ConnectionCallback<List<DatabaseTable>>) connection -> {
                    DatabaseMetaData metadata = connection.getMetaData();
                    String catalog = connection.getCatalog();
                    List<DatabaseTable> result = new ArrayList<>(tableNames.length);
                    for (String name : tableNames) {
                        DatabaseTable table = DatabaseTable.builder().tableName(name).build();
                        try (ResultSet rows = metadata.getColumns(catalog, null, name, null)) {
                            table.setColumns(getColumnsFromResultSet(rows));
                        }
                        try (ResultSet rows = metadata.getPrimaryKeys(catalog, null, name)) {
                            table.setPrimaryKeys(getPKsFromResultSet(rows));
                        }
                        try (ResultSet rows = metadata.getImportedKeys(catalog, null, name)) {
                            table.setForeignKeys(getFKsFromResultSet(rows));
                        }
                        result.add(table);
                    }
                    return result;
                });
    }

    private static void validateTableNames(String[] names) {
        if (names == null || names.length > 128) throw new IllegalArgumentException("At most 128 table names are allowed");
        for (String name : names)
            if (name == null || name.isBlank() || name.length() > 512)
                throw new IllegalArgumentException("Invalid table name");
    }

    private <T> List<T> withMetadata(String tenantId, MetadataQuery query, ResultReader<T> reader) {
        JdbcTemplate template = connectionManager.getNewConnection(tenantId);
        return template.execute((org.springframework.jdbc.core.ConnectionCallback<List<T>>) connection -> {
            try (ResultSet rows = query.execute(connection.getMetaData())) {
                return reader.read(rows);
            }
        });
    }

    @FunctionalInterface
    private interface MetadataQuery { ResultSet execute(DatabaseMetaData metadata) throws SQLException; }
    @FunctionalInterface
    private interface ResultReader<T> { List<T> read(ResultSet rows) throws SQLException; }

    private List<PrimaryKey> getPKsFromResultSet(ResultSet pkSet) throws SQLException {
        List<PrimaryKey> primaryKeys = new ArrayList<>();
        while(pkSet.next()) {
            primaryKeys.add(PrimaryKey.builder()
                    .tableName(pkSet.getString("TABLE_NAME"))
                    .columnName(pkSet.getString("COLUMN_NAME"))
                    .build());
        }

        return primaryKeys;
    }

    private List<ForeignKey> getFKsFromResultSet(ResultSet fkSet) throws SQLException {
        List<ForeignKey> foreignKeys = new ArrayList<>();
        while(fkSet.next()) {
            foreignKeys.add(ForeignKey.builder()
                    .pkTableName(fkSet.getString("PKTABLE_NAME"))
                    .pkColumnName(fkSet.getString("PKCOLUMN_NAME"))
                    .fkTableName(fkSet.getString("FKTABLE_NAME"))
                    .fkColumnName(fkSet.getString("FKCOLUMN_NAME"))
                    .build());
        }

        return foreignKeys;
    }
    private List<DatabaseTable> getTablesFromResultSet(ResultSet tablesSet) throws SQLException {
        List<DatabaseTable> databaseTables = new ArrayList<>();
        while(tablesSet.next()) {
            databaseTables.add(DatabaseTable.builder()
                .tableName(tablesSet.getString("TABLE_NAME"))
                .tableType(tablesSet.getString("TABLE_TYPE"))
                .build());
        }

        databaseTables.sort(Comparator.comparing(DatabaseTable::getTableName));
        return databaseTables;
    }

    private List<DatabaseColumn> getColumnsFromResultSet(ResultSet columnSet) throws SQLException {
        List<DatabaseColumn> databaseColumns = new ArrayList<>();
        while(columnSet.next()) {
            databaseColumns.add(DatabaseColumn.builder()
                .columnName(columnSet.getString("COLUMN_NAME"))
                .originalDataType(columnSet.getString("TYPE_NAME"))
                .columnSize(columnSet.getInt("COLUMN_SIZE"))
                .isNullable("YES".equals(columnSet.getString("IS_NULLABLE")))
                .build());
        }

        databaseColumns.sort(Comparator.comparing(DatabaseColumn::getColumnName));
        return databaseColumns;
    }

}
