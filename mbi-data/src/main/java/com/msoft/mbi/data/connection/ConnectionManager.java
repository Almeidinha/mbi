package com.msoft.mbi.data.connection;

import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.model.BITenantEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConnectionManager {
    private final AccessPolicy access;
    private final ReportingConnectionPolicy policy;
    @Value("${mbi.reporting.query-timeout-seconds:30}")
    private int queryTimeoutSeconds;

    public JdbcTemplate getNewConnection(UUID id) {
        return getNewConnection(access.requireConnection(id));
    }
    public JdbcTemplate getNewConnection(String id) { return getNewConnection(UUID.fromString(id)); }
    public JdbcTemplate getNewConnection(BITenantEntity supplied) {
        BITenantEntity connection = access.requireConnection(supplied.getId());
        policy.validate(connection);
        // Unpooled on purpose: creating a new Hikari pool per call leaked pools and threads.
        // JdbcTemplate owns each borrowed connection; metadata callbacks close theirs explicitly.
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName(switch (connection.getDatabaseType()) {
            case MYSQL -> "com.mysql.cj.jdbc.Driver";
            case MSSQL -> "com.microsoft.sqlserver.jdbc.SQLServerDriver";
            case ORACLE -> "oracle.jdbc.OracleDriver";
            case POSTGRE -> "org.postgresql.Driver";
            case DB2 -> "com.ibm.db2.jcc.DB2Driver";
            case INFORMIX -> "com.informix.jdbc.IfxDriver";
            case OPENEDGE -> "com.ddtek.jdbc.openedge.OpenEdgeDriver";
        });
        if (connection.getDatabaseType() == com.msoft.mbi.model.support.DatabaseType.MYSQL) {
            java.util.Properties properties = new java.util.Properties();
            properties.setProperty("useCursorFetch","true");
            properties.setProperty("useServerPrepStmts","true");
            dataSource.setConnectionProperties(properties);
        }
        dataSource.setUrl(connection.getUrl());
        dataSource.setUsername(connection.getUsername());
        dataSource.setPassword(connection.getPassword());
        JdbcTemplate template = new JdbcTemplate(dataSource);
        template.setQueryTimeout(Math.max(1, queryTimeoutSeconds));
        return template;
    }
    public NamedParameterJdbcTemplate getNewNamedParamConnection(BITenantEntity connection) {
        return new NamedParameterJdbcTemplate(getNewConnection(connection));
    }
}
