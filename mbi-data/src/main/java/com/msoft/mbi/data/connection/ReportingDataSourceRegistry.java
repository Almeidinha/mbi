package com.msoft.mbi.data.connection;

import com.msoft.mbi.model.BITenantEntity;
import com.msoft.mbi.model.support.DatabaseType;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded registry of pooled reporting datasources. Pools are keyed by the full connection
 * configuration (URL, user, password fingerprint, database type), so editing a connection
 * transparently gets a fresh pool, and access-ordered eviction closes the least recently used
 * pool instead of leaking pools and threads.
 */
@Component
public class ReportingDataSourceRegistry {

    private final Map<String, HikariDataSource> pools = new LinkedHashMap<>(16, 0.75f, true);

    @Value("${mbi.reporting.max-pools:8}")
    private int maxPools = 8;

    @Value("${mbi.reporting.pool-size:2}")
    private int poolSize = 2;

    public synchronized DataSource dataSource(BITenantEntity connection) {
        String key = key(connection);
        HikariDataSource existing = pools.get(key);
        if (existing != null && !existing.isClosed()) {
            return existing;
        }
        while (pools.size() >= Math.max(1, maxPools)) {
            evictEldest();
        }
        HikariDataSource created = create(connection);
        pools.put(key, created);
        return created;
    }

    private void evictEldest() {
        Iterator<Map.Entry<String, HikariDataSource>> iterator = pools.entrySet().iterator();
        if (!iterator.hasNext()) return;
        HikariDataSource eldest = iterator.next().getValue();
        iterator.remove();
        eldest.close();
    }

    private HikariDataSource create(BITenantEntity connection) {
        HikariConfig config = new HikariConfig();
        config.setPoolName("mbi-report-" + connection.getId());
        config.setDriverClassName(driver(connection.getDatabaseType()));
        config.setJdbcUrl(connection.getUrl());
        config.setUsername(connection.getUsername());
        config.setPassword(connection.getPassword());
        config.setMaximumPoolSize(Math.max(1, poolSize));
        config.setMinimumIdle(0);
        config.setConnectionTimeout(10_000);
        config.setIdleTimeout(60_000);
        config.setMaxLifetime(10 * 60_000);
        if (connection.getDatabaseType() == DatabaseType.MYSQL) {
            // Cursor fetch avoids buffering the whole report result in the driver.
            config.addDataSourceProperty("useCursorFetch", "true");
            config.addDataSourceProperty("useServerPrepStmts", "true");
        }
        return new HikariDataSource(config);
    }

    private static String driver(DatabaseType type) {
        return switch (type) {
            case MYSQL -> "com.mysql.cj.jdbc.Driver";
            case MSSQL -> "com.microsoft.sqlserver.jdbc.SQLServerDriver";
            case ORACLE -> "oracle.jdbc.OracleDriver";
            case POSTGRE -> "org.postgresql.Driver";
            case DB2 -> "com.ibm.db2.jcc.DB2Driver";
            case INFORMIX -> "com.informix.jdbc.IfxDriver";
            case OPENEDGE -> "com.ddtek.jdbc.openedge.OpenEdgeDriver";
        };
    }

    private static String key(BITenantEntity connection) {
        return connection.getId() + "|" + connection.getDatabaseTypeValue() + "|"
                + connection.getUrl() + "|" + connection.getUsername() + "|"
                + fingerprint(connection.getPassword());
    }

    private static String fingerprint(String secret) {
        if (secret == null) return "-";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(secret.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @PreDestroy
    public synchronized void shutdown() {
        pools.values().forEach(HikariDataSource::close);
        pools.clear();
    }
}
