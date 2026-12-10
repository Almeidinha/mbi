package com.msoft.mbi.web.config;

import com.msoft.mbi.model.security.ConnectionSecretConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** One-time transitions; existing non-default passwords are never reset on restart. */
@Component
public class SecurityBootstrap implements ApplicationRunner {
    private static final String LEGACY_PASSWORD = "$2a$10$nTnlwFms8RJVeb8KroNAMeU1C3z259VXombRJEARgicUuCjDZVv/2";
    private final JdbcTemplate jdbc;
    private final ConnectionSecretConverter secrets;
    private final PasswordEncoder encoder;
    private final String bootstrapPassword;

    public SecurityBootstrap(JdbcTemplate jdbc, ConnectionSecretConverter secrets, PasswordEncoder encoder,
                             @Value("${mbi.bootstrap.admin-password:}") String bootstrapPassword) {
        this.jdbc = jdbc;
        this.secrets = secrets;
        this.encoder = encoder;
        this.bootstrapPassword = bootstrapPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        record StoredSecret(byte[] id, String password, long version) { }
        var connections = jdbc.query("SELECT id, password, row_version FROM bi_tenants",
                (row, index) -> new StoredSecret(row.getBytes("id"), row.getString("password"), row.getLong("row_version")));
        for (StoredSecret connection : connections) {
            if (!connection.password().startsWith(ConnectionSecretConverter.PREFIX)) {
                jdbc.update("UPDATE bi_tenants SET password = ?, row_version = row_version + 1 WHERE id = ? AND password = ? AND row_version = ?",
                        secrets.convertToDatabaseColumn(connection.password()), connection.id(), connection.password(), connection.version());
            } else {
                // Fail startup on the wrong key rather than accepting an unusable credential store.
                secrets.convertToEntityAttribute(connection.password());
            }
        }
        if (!bootstrapPassword.isEmpty()) {
            com.msoft.mbi.data.security.PasswordPolicy.validate(bootstrapPassword);
            jdbc.update("UPDATE bi_user SET password = ?, is_active = true, password_updated = true, row_version = row_version + 1 " +
                            "WHERE id = 1 AND email = 'bidemo@gmail.com' AND company_id = 1 AND user_group_id = 1 AND password = ?",
                    encoder.encode(bootstrapPassword), LEGACY_PASSWORD);
        }
    }
}
