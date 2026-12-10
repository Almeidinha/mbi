package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.data.DatabaseColumn;
import com.msoft.mbi.data.api.data.DatabaseTable;
import com.msoft.mbi.data.services.DatabaseInfoService;
import com.msoft.mbi.web.requests.TablesRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Tag(name = "Database Info", description = "External reporting database metadata operations")
@RestController
@RequestMapping("/api/v1/database")
@RequiredArgsConstructor
public class DatabaseInfoController {

    private final DatabaseInfoService databaseInfoService;

    @GetMapping("/tables")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get database tables", description = "Retrieves the list of tables from an external reporting database")
    @ApiResponse(responseCode = "200", description = "Database tables",
            content = @Content(schema = @Schema(implementation = DatabaseTable.class)))
    public ResponseEntity<List<DatabaseTable>> getDatabaseTables(
            @Parameter(description = "Tenant/connection ID", required = true) @RequestParam("tenantId") String tenantId) {

        List<DatabaseTable> databaseTables = databaseInfoService.getTables(tenantId);

        return ResponseEntity.ok(databaseTables);
    }

    @PostMapping("/tables")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get database tables with columns", description = "Retrieves columns for specified tables from an external reporting database")
    @ApiResponse(responseCode = "200", description = "Tables with columns")
    public ResponseEntity<List<Map<String, List<DatabaseColumn>>>> getDatabaseTablesWithColumns(@RequestBody TablesRequest tablesRequest) {

        return ResponseEntity.ok(databaseInfoService.getColumnsForTables(tablesRequest.getTenantId(), tablesRequest.getTableNames()));
    }

    @PostMapping("/tables/full")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get tables with columns and keys", description = "Retrieves full table details including columns and keys")
    @ApiResponse(responseCode = "200", description = "Tables with columns and keys")
    public ResponseEntity<List<DatabaseTable>> getTablesWithColumnsAndKeys(@RequestBody TablesRequest tablesRequest) {
        return ResponseEntity.ok(databaseInfoService.getTableDetails(tablesRequest.getTenantId(), tablesRequest.getTableNames()));
    }

    @GetMapping("/tables/columns")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get database table columns", description = "Retrieves columns for specified tables from an external reporting database")
    @ApiResponse(responseCode = "200", description = "Table columns")
    public ResponseEntity<List<Map<String, List<DatabaseColumn>>>> getDatabaseTableColumns(
            @Parameter(description = "Tenant/connection ID", required = true) @RequestParam("tenantId") String tenantId,
            @Parameter(description = "Table names", required = true) @RequestParam("tableName") String[] tableNames) {
        return ResponseEntity.ok(databaseInfoService.getColumnsForTables(tenantId, tableNames));
    }

    @GetMapping("/columns")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get database columns", description = "Retrieves columns for a specific table from an external reporting database")
    @ApiResponse(responseCode = "200", description = "Database columns",
            content = @Content(schema = @Schema(implementation = DatabaseColumn.class)))
    public ResponseEntity<List<DatabaseColumn>> getDatabaseColumns(
            @Parameter(description = "Tenant/connection ID", required = true) @RequestParam("tenantId") String tenantId,
            @Parameter(description = "Table name", required = true) @RequestParam("tableName") String tableName) {

        List<DatabaseColumn> databaseColumns = databaseInfoService.getColumns(tenantId, tableName);

        return ResponseEntity.ok(databaseColumns);
    }
}
