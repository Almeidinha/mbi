package com.msoft.mbi.data.api.dtos;

import com.msoft.mbi.model.support.DatabaseType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/** Compact view of a connection for pickers/dropdowns; avoids over-fetching the full BITenantDTO. */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ConnectionListDTO {

    private UUID id;

    private String connectionName;

    private DatabaseType databaseType;

    private String host;

    private Integer port;
}
