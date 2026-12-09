package com.msoft.mbi.data.connection;

import com.msoft.mbi.model.BITenantEntity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/** Fail closed: reporting destinations are provisioned by the operator, not API callers. */
@Component
public class ReportingConnectionPolicy {
    private final Set<String> allowedHosts;
    private static final Set<String> OPTIONS = Set.of("databasename", "database", "encrypt", "trustservercertificate",
            "allowpublickeyretrieval", "sslmode", "usessl", "servertimezone", "characterencoding",
            "servicename", "sid", "applicationname",
            "logintimeout", "sockettimeout", "connecttimeout");

    public ReportingConnectionPolicy(@Value("${mbi.reporting.allowed-hosts:}") String hosts) {
        allowedHosts = Arrays.stream(hosts.split(",")).map(String::trim)
                .map(value -> value.toLowerCase(java.util.Locale.ROOT)).filter(value -> !value.isEmpty()).collect(Collectors.toSet());
    }

    public void validate(BITenantEntity connection) {
        String url = connection.getUrl();
        if (url == null || !url.startsWith("jdbc:") || url.contains("\n") || url.contains("\r")) {
            throw new IllegalArgumentException("A network JDBC URL is required");
        }
        if (connection.getDatabaseType() == null) throw new IllegalArgumentException("Database type is required");
        String expected = switch (connection.getDatabaseType()) {
            case MYSQL -> "jdbc:mysql://";
            case MSSQL -> "jdbc:sqlserver://";
            case ORACLE -> "jdbc:oracle:thin:@//";
            case POSTGRE -> "jdbc:postgresql://";
            case DB2 -> "jdbc:db2://";
            case INFORMIX -> "jdbc:informix-sqli://";
            case OPENEDGE -> "jdbc:datadirect:openedge://";
        };
        if (!url.startsWith(expected)) throw new IllegalArgumentException("JDBC URL does not match the database type");
        String address = url.substring(expected.length()).split("[;?]", 2)[0];
        URI endpoint;
        try { endpoint = URI.create("tcp://" + address); }
        catch (IllegalArgumentException exception) { throw new IllegalArgumentException("Invalid reporting destination"); }
        if (endpoint.getHost() == null || endpoint.getUserInfo() != null || endpoint.getFragment() != null
                || !endpoint.getRawPath().matches("[A-Za-z0-9_.$/\\-]*")
                || !allowedHosts.contains(endpoint.getHost().toLowerCase(java.util.Locale.ROOT))) {
            throw new IllegalArgumentException("Reporting host is not allowed by mbi.reporting.allowed-hosts");
        }
        // Block client-controlled driver plugins, local-file access, and embedded credentials.
        String[] parts = url.split("[?;&]");
        for (int i = 1; i < parts.length; i++) {
            String option = parts[i].split("=", 2)[0].toLowerCase(java.util.Locale.ROOT);
            if (!option.isBlank() && !OPTIONS.contains(option)) {
                throw new IllegalArgumentException("Unsupported reporting JDBC option: " + option);
            }
        }
    }
}
