package com.msoft.mbi.data.connection;
import com.msoft.mbi.model.BITenantEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
class ReportingConnectionPolicyTest {
    private BITenantEntity mysql(String url) {
        BITenantEntity entity = new BITenantEntity(); entity.setDatabaseTypeValue(0); entity.setUrl(url); return entity;
    }
    @Test void mysqlZeroTypeWorksForNewAndReloadedConnections() {
        BITenantEntity entity = mysql("jdbc:mysql://reporting:3306/data?sslMode=REQUIRED");
        assertEquals(com.msoft.mbi.model.support.DatabaseType.MYSQL, entity.getDatabaseType());
        assertDoesNotThrow(() -> new ReportingConnectionPolicy("reporting").validate(entity));
    }
    @Test void emptyAllowlistFailsClosed() {
        assertThrows(IllegalArgumentException.class, () -> new ReportingConnectionPolicy("").validate(mysql("jdbc:mysql://reporting/data")));
    }
    @ParameterizedTest @ValueSource(strings={"jdbc:mysql://other/data", "jdbc:mysql://reporting.evil/data", "jdbc:mysql://reporting@other/data", "jdbc:mysql://reporting,other/data", "jdbc:mysql://reporting/data?autoDeserialize=true", "jdbc:mysql://reporting/data?socketFactory=evil", "jdbc:mysql://reporting/data?user=root&password=secret", "jdbc:h2:mem:test", "jdbc:mysql://reporting/data?serverName=other", "jdbc:mysql://reporting/data:socketFactory=evil"})
    void rejectsUnapprovedHostsAndDriverOptions(String url) {
        assertThrows(IllegalArgumentException.class, () -> new ReportingConnectionPolicy("reporting").validate(mysql(url)));
    }
}
