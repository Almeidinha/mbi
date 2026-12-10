package com.msoft.mbi.data.connection;

import com.msoft.mbi.data.services.impl.DatabaseInfoServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import javax.sql.DataSource;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DatabaseMetadataResourcesTest {
    @Test void closesMetadataResultSetAndConnection() throws Exception {
        ConnectionManager manager = mock(ConnectionManager.class);
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        ResultSet rows = mock(ResultSet.class);
        when(manager.getNewConnection("tenant")).thenReturn(new JdbcTemplate(source));
        when(source.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getConnection()).thenReturn(connection);
        when(metadata.getTables(null,null,"%",new String[]{"TABLE","VIEW"})).thenReturn(rows);
        assertTrue(new DatabaseInfoServiceImpl(manager).getTables("tenant").isEmpty());
        verify(rows).close();
        verify(connection).close();
    }
    @Test void accessDenialIsNotSwallowedAsANullSuccess() {
        ConnectionManager manager = mock(ConnectionManager.class);
        when(manager.getNewConnection("foreign")).thenThrow(new AccessDeniedException("Access denied"));
        assertThrows(AccessDeniedException.class, () -> new DatabaseInfoServiceImpl(manager).getTables("foreign"));
    }
    @Test void fullMetadataBatchReusesOneConnectionAndClosesEveryCursor() throws Exception {
        ConnectionManager manager = mock(ConnectionManager.class);
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        when(manager.getNewConnection("tenant")).thenReturn(new JdbcTemplate(source));
        when(source.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metadata);
        when(connection.getCatalog()).thenReturn("catalog");
        for (String name : new String[]{"sales", "orders"}) {
            when(metadata.getColumns("catalog", null, name, null)).thenReturn(mock(ResultSet.class));
            when(metadata.getPrimaryKeys("catalog", null, name)).thenReturn(mock(ResultSet.class));
            when(metadata.getImportedKeys("catalog", null, name)).thenReturn(mock(ResultSet.class));
        }
        var tables = new DatabaseInfoServiceImpl(manager).getTableDetails("tenant", new String[]{"sales", "orders"});
        assertEquals(java.util.List.of("sales", "orders"), tables.stream().map(com.msoft.mbi.data.api.data.DatabaseTable::getTableName).toList());
        verify(source, times(1)).getConnection();
        for (String name : new String[]{"sales", "orders"}) {
            verify(metadata.getColumns("catalog", null, name, null)).close();
            verify(metadata.getPrimaryKeys("catalog", null, name)).close();
            verify(metadata.getImportedKeys("catalog", null, name)).close();
        }
        verify(connection).close();
    }

    @Test void closesBatchResourcesWhenReadingFails() throws Exception {
        ConnectionManager manager = mock(ConnectionManager.class);
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metadata = mock(DatabaseMetaData.class);
        ResultSet rows = mock(ResultSet.class);
        when(manager.getNewConnection("tenant")).thenReturn(new JdbcTemplate(source));
        when(source.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metadata);
        when(metadata.getColumns(null, null, "sales", null)).thenReturn(rows);
        when(rows.next()).thenThrow(new SQLException("failure"));
        assertThrows(org.springframework.dao.DataAccessException.class,
                () -> new DatabaseInfoServiceImpl(manager).getColumnsForTables("tenant", new String[]{"sales"}));
        verify(rows).close();
        verify(connection).close();
    }

    @Test void rejectsOversizedMetadataBatchesBeforeOpeningConnections() {
        ConnectionManager manager = mock(ConnectionManager.class);
        var service = new DatabaseInfoServiceImpl(manager);
        assertThrows(IllegalArgumentException.class, () -> service.getTableDetails("tenant", new String[129]));
        assertThrows(IllegalArgumentException.class, () -> service.getColumnsForTables("tenant", new String[]{null}));
        verifyNoInteractions(manager);
    }
}
