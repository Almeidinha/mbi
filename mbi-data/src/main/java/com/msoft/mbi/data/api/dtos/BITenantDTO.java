package com.msoft.mbi.data.api.dtos;

import com.msoft.mbi.model.support.DatabaseType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.UUID;

@EqualsAndHashCode(callSuper = true)
@Data
@AllArgsConstructor
@NoArgsConstructor
public class BITenantDTO extends BaseDTO {

    private UUID id;

    private Integer version;

    private String connectionName;

    private Integer companyId;

    private Integer databaseTypeValue;

    private DatabaseType databaseType;

    private String url;

    private String host;

    private String instance;

    private String databaseName;

    private String service;

    private String informixServer;

    private Boolean informixOnline;

    private Integer port;

    private String sid;

    private String dateFormat;

    private String decimalSeparator;

    private String extraProperties;

    private String username;

    // Password is write-only: accepted on create/update, never serialized in responses.
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    private String password;
}
