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
}
