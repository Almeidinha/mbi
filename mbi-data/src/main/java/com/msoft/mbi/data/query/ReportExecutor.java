package com.msoft.mbi.data.query;

import com.msoft.mbi.cube.limits.ReportBudget;
import com.msoft.mbi.cube.limits.ReportLimitException;
import com.msoft.mbi.data.api.data.exception.BIException;
import com.msoft.mbi.data.api.data.indicator.Indicator;
import com.msoft.mbi.data.connection.ConnectionManager;
import com.msoft.mbi.model.BITenantEntity;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.concurrent.Semaphore;

@Log4j2
@Component
public class ReportExecutor {

    private final ConnectionManager connections;
    private final ReportingQueryCompiler compiler;
    private final ReportSettings settings;
    private final Semaphore permits;
    private final java.util.concurrent.ScheduledThreadPoolExecutor deadlines;

    public ReportExecutor(ConnectionManager connections,ReportingQueryCompiler compiler,ReportSettings settings) {
        this.connections = connections; this.compiler = compiler; this.settings = settings;
        settings.limits(); // Fail configuration at startup rather than on the first request.
        permits = new Semaphore(settings.getMaxConcurrentReports());
        deadlines = new java.util.concurrent.ScheduledThreadPoolExecutor(settings.getMaxConcurrentReports(),task -> {
            Thread thread = new Thread(task,"mbi-report-cancellation"); thread.setDaemon(true); return thread;
        });
        deadlines.setRemoveOnCancelPolicy(true);
    }

    @FunctionalInterface
    public interface Renderer<T> { T render(Indicator indicator) throws BIException; }

    public <T> T execute(Indicator indicator,BITenantEntity connection,Renderer<T> renderer) throws BIException {
        Instant start = Instant.now();
        if (!permits.tryAcquire()) throw new ReportLimitException("REPORT_CONCURRENCY_LIMIT");
        try {
            ReportBudget budget = new ReportBudget(settings.limits());
            indicator.setDatabaseType(connection.getDatabaseType());
            BoundQuery query = compiler.compile(indicator);
            budget.check();
            indicator.setReportBudget(budget);
            indicator.startTableProcess();
            budget.check();
            var template = connections.getNewConnection(connection);
            try {
                template.execute(jdbc -> {
                    budget.check();
                    jdbc.setReadOnly(true);
                    return jdbc.prepareStatement(query.sql(),ResultSet.TYPE_FORWARD_ONLY,ResultSet.CONCUR_READ_ONLY);
                }, (org.springframework.jdbc.core.PreparedStatementCallback<Void>) statement -> {
                    // These settings run after JdbcTemplate's defaults, immediately before execution.
                    statement.setMaxRows((int) settings.getMaxRows() + 1);
                    statement.setFetchSize((int) Math.min(settings.getFetchSize(),settings.getMaxRows() + 1));
                    statement.setQueryTimeout(Math.min(template.getQueryTimeout(),budget.remainingSeconds()));
                    query.bind(statement);
                    var deadline = deadlines.schedule(() -> {
                        try { statement.cancel(); } catch (java.sql.SQLException ignored) { }
                    },budget.remainingNanos(),java.util.concurrent.TimeUnit.NANOSECONDS);
                    try (ResultSet rows = statement.executeQuery()) {
                        if (rows.getMetaData().getColumnCount() > 128) throw new ReportLimitException("REPORT_FIELD_LIMIT");
                        indicator.processCube(GuardedResultSet.wrap(rows,budget));
                        return null;
                    } catch (BIException exception) {
                        budget.check();
                        throw new IllegalStateException("Could not process reporting data",exception);
                    } catch (ReportLimitException exception) {
                        try { statement.cancel(); } catch (java.sql.SQLException ignored) { }
                        throw exception;
                    } finally { deadline.cancel(false); }
                });
            } catch (org.springframework.dao.QueryTimeoutException timeout) {
                throw new ReportLimitException("REPORT_TIMEOUT");
            } catch (org.springframework.dao.DataAccessException failure) {
                budget.check();
                throw failure;
            }
            budget.check();
            T result = renderer.render(indicator);
            budget.check();
            return result;
        } catch (BIException failure) {
            Throwable cause = failure;
            while (cause != null) {
                if (cause instanceof ReportLimitException limit) throw limit;
                if (cause instanceof java.sql.SQLTimeoutException) throw new ReportLimitException("REPORT_TIMEOUT");
                cause = cause.getCause();
            }
            throw failure;
        } catch (org.springframework.dao.QueryTimeoutException timeout) {
            throw new ReportLimitException("REPORT_TIMEOUT");
        } finally {
            permits.release();
            long ms = java.time.Duration.between(start, Instant.now()).toMillis();
            log.info("Report execution: indicatorCode={} connection={} {}ms",
                    indicator.getCode(), connection.getId(), ms);
        }
    }
    @jakarta.annotation.PreDestroy
    public void shutdown() { deadlines.shutdownNow(); }
}
