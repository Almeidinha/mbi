package com.msoft.mbi.web.config;

import org.junit.jupiter.api.Test;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.Statement;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SchemaInitTest {
    @Test void rejectsSchemaSqlBeforeOpeningAnyConnection() {
        DataSource source = mock(DataSource.class);
        for (String name : new String[]{"db; DROP DATABASE biserver", "db`", "", "x".repeat(65)})
            assertThrows(IllegalArgumentException.class, () -> new SchemaInit.SchemaInitBean(source, name));
        verifyNoInteractions(source);
    }

    @Test void quotesValidIdentifiersAndClosesDdlResources() throws Exception {
        DataSource source = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        Statement statement = mock(Statement.class);
        when(source.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(statement);
        new SchemaInit.SchemaInitBean(source, "biserver").afterPropertiesSet();
        verify(statement).execute("create schema if not exists `biserver`");
        verify(statement).close();
        verify(connection).close();
    }
}
