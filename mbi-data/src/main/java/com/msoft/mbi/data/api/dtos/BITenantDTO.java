package com.msoft.mbi.data.api.dtos;

import com.msoft.mbi.model.support.DatabaseType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "Database connection (tenant) data transfer object")
public class BITenantDTO extends BaseDTO {

    @Schema(description = "Connection UUID", example = "93e3096f-03b8-4793-b450-6af5a29cafe9")
    private UUID id;

    @Schema(description = "Optimistic lock version", example = "0")
    private Integer version;

    @Schema(description = "Connection name", example = "Reporting DB")
    private String connectionName;

    @Schema(description = "Company ID", example = "9001")
    private Integer companyId;

    @Schema(description = "Database type code (0=MySQL, 1=MSSQL, 2=Oracle, 3=Postgre, 4=DB2, 5=Informix, 6=OpenEdge)", example = "0")
    private Integer databaseTypeValue;

    @Schema(description = "Database type (derived from databaseTypeValue)")
    private DatabaseType databaseType;

    @Schema(description = "JDBC URL", example = "jdbc:mysql://localhost:3306/reporting")
    private String url;

    @Schema(description = "Database host", example = "localhost")
    private String host;

    @Schema(description = "Database instance")
    private String instance;

    @Schema(description = "Database name")
    private String databaseName;

    @Schema(description = "Service name")
    private String service;

    @Schema(description = "Informix server")
    private String informixServer;

    @Schema(description = "Informix online flag")
    private Boolean informixOnline;

    @Schema(description = "Port number", example = "3306")
    private Integer port;

    @Schema(description = "SID")
    private String sid;

    @Schema(description = "Date format", example = "yyyy-MM-dd")
    private String dateFormat;

    @Schema(description = "Decimal separator", example = ".")
    private String decimalSeparator;

    @Schema(description = "Extra properties JSON")
    private String extraProperties;

    @Schema(description = "Username")
    private String username;

    // Password is write-only: accepted on create/update, never serialized in responses.
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    @Schema(description = "Password (write-only, never returned in responses)", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String password;
}
