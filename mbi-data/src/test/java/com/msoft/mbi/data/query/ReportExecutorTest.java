package com.msoft.mbi.data.query;

import com.msoft.mbi.cube.limits.ReportLimitException;
import com.msoft.mbi.data.api.data.indicator.Indicator;
import com.msoft.mbi.data.connection.ConnectionManager;
import com.msoft.mbi.model.BITenantEntity;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReportExecutorTest {
    @Test void concurrencyPermitCoversRenderingAndIsReleasedOnSuccessAndFailure() throws Exception {
        ConnectionManager connections = mock(ConnectionManager.class);
        ReportingQueryCompiler compiler = mock(ReportingQueryCompiler.class);
        ReportSettings settings = new ReportSettings(); settings.setMaxConcurrentReports(1);
        Indicator indicator = mock(Indicator.class); BITenantEntity connection = new BITenantEntity();
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(compiler.compile(indicator)).thenReturn(new BoundQuery("SELECT 1",List.of()));
        when(connections.getNewConnection(connection)).thenReturn(jdbc);
        ReportExecutor executor = new ReportExecutor(connections,compiler,settings);
        ExecutorService worker = Executors.newSingleThreadExecutor();
        CountDownLatch rendering = new CountDownLatch(1), finish = new CountDownLatch(1);
        try {
            Future<String> first = worker.submit(() -> executor.execute(indicator,connection,report -> {
                rendering.countDown();
                try { if (!finish.await(5,TimeUnit.SECONDS)) throw new IllegalStateException("test synchronization timeout"); }
                catch (InterruptedException exception) { Thread.currentThread().interrupt(); throw new IllegalStateException(exception); }
                return "first";
            }));
            assertTrue(rendering.await(5,TimeUnit.SECONDS));
            assertEquals("REPORT_CONCURRENCY_LIMIT",assertThrows(ReportLimitException.class,
                    () -> executor.execute(indicator,connection,report -> "second")).getCode());
            finish.countDown(); assertEquals("first",first.get(5,TimeUnit.SECONDS));
            assertThrows(IllegalStateException.class,() -> executor.execute(indicator,connection,report -> { throw new IllegalStateException("render failure"); }));
            assertEquals("after",executor.execute(indicator,connection,report -> "after"));
        } finally { finish.countDown(); worker.shutdownNow(); executor.shutdown(); }
    }
    @Test void resourceExceptionsAreNotHiddenByLegacyCheckedWrappers() throws Exception {
        var connections = mock(ConnectionManager.class); var compiler = mock(ReportingQueryCompiler.class);
        Indicator indicator = mock(Indicator.class); when(compiler.compile(indicator)).thenReturn(new BoundQuery("SELECT 1",List.of()));
        doThrow(new com.msoft.mbi.data.api.data.exception.BIGeneralException(new ReportLimitException("REPORT_CELL_LIMIT")))
                .when(indicator).startTableProcess();
        ReportExecutor executor = new ReportExecutor(connections,compiler,new ReportSettings());
        try {
            assertEquals("REPORT_CELL_LIMIT",assertThrows(ReportLimitException.class,() -> executor.execute(indicator,new BITenantEntity(),report -> "unused")).getCode());
            verifyNoInteractions(connections);
        } finally { executor.shutdown(); }
    }
    @Test void deadlineCancelsABlockedStatementAndClosesJdbcResources() throws Exception {
        var connections = mock(ConnectionManager.class); var compiler = mock(ReportingQueryCompiler.class);
        Indicator indicator = mock(Indicator.class); BITenantEntity tenant = new BITenantEntity();
        var source = mock(javax.sql.DataSource.class); var connection = mock(java.sql.Connection.class);
        var statement = mock(java.sql.PreparedStatement.class); CountDownLatch cancelled = new CountDownLatch(1);
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement("SELECT 1",java.sql.ResultSet.TYPE_FORWARD_ONLY,java.sql.ResultSet.CONCUR_READ_ONLY)).thenReturn(statement);
        doAnswer(call -> { cancelled.countDown(); return null; }).when(statement).cancel();
        when(statement.executeQuery()).thenAnswer(call -> {
            assertTrue(cancelled.await(3,TimeUnit.SECONDS),"The deadline must cancel the blocked statement");
            throw new java.sql.SQLTimeoutException("Test query timed out");
        });
        JdbcTemplate template = new JdbcTemplate(source); template.setQueryTimeout(30);
        template.setExceptionTranslator(new org.springframework.jdbc.support.SQLExceptionSubclassTranslator());
        when(connections.getNewConnection(tenant)).thenReturn(template);
        when(compiler.compile(indicator)).thenReturn(new BoundQuery("SELECT 1",List.of()));
        ReportSettings settings = new ReportSettings(); settings.setProcessingTimeoutMillis(500);
        ReportExecutor executor = new ReportExecutor(connections,compiler,settings);
        try {
            assertEquals("REPORT_TIMEOUT",assertThrows(ReportLimitException.class,() -> executor.execute(indicator,tenant,report -> "unused")).getCode());
            verify(statement).cancel(); verify(statement).close(); verify(connection).close();
        } finally { executor.shutdown(); }
    }
}
