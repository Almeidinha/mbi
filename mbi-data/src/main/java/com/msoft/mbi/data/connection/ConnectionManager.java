package com.msoft.mbi.data.connection;

import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.model.BITenantEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConnectionManager {
    private final AccessPolicy access;
    private final ReportingConnectionPolicy policy;
    private final ReportingDataSourceRegistry registry;
    @Value("${mbi.reporting.query-timeout-seconds:30}")
    private int queryTimeoutSeconds;

    public JdbcTemplate getNewConnection(UUID id) {
        return getNewConnection(access.requireConnection(id));
    }
    public JdbcTemplate getNewConnection(String id) { return getNewConnection(UUID.fromString(id)); }
    public JdbcTemplate getNewConnection(BITenantEntity supplied) {
        BITenantEntity connection = access.requireConnection(supplied.getId());
        policy.validate(connection);
        // The registry owns a small bounded set of pools, keyed by connection configuration
        // and closed on eviction/shutdown, so repeated reports do not leak pools or threads.
        JdbcTemplate template = new JdbcTemplate(registry.dataSource(connection));
        template.setQueryTimeout(Math.max(1, queryTimeoutSeconds));
        return template;
    }
    public NamedParameterJdbcTemplate getNewNamedParamConnection(BITenantEntity connection) {
        return new NamedParameterJdbcTemplate(getNewConnection(connection));
    }
}
