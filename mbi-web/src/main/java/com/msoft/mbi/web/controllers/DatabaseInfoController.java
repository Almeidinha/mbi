package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.data.DatabaseColumn;
import com.msoft.mbi.data.api.data.DatabaseTable;
import com.msoft.mbi.data.services.DatabaseInfoService;
import com.msoft.mbi.web.requests.TablesRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/database")
@RequiredArgsConstructor
public class DatabaseInfoController {

    private final DatabaseInfoService databaseInfoService;

    @GetMapping("/tables")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<List<DatabaseTable>> getDatabaseTables(
            @RequestParam("tenantId") String tenantId) {

        List<DatabaseTable> databaseTables = databaseInfoService.getTables(tenantId);

        return ResponseEntity.ok(databaseTables);
    }

    @PostMapping("/tables")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<List<Map<String, List<DatabaseColumn>>>> getDatabaseTablesWithColumns(@RequestBody TablesRequest tablesRequest) {

        return ResponseEntity.ok(databaseInfoService.getColumnsForTables(tablesRequest.getTenantId(), tablesRequest.getTableNames()));
    }

    @PostMapping("/tables/full")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<List<DatabaseTable>> getTablesWithColumnsAndKeys(@RequestBody TablesRequest tablesRequest) {
        return ResponseEntity.ok(databaseInfoService.getTableDetails(tablesRequest.getTenantId(), tablesRequest.getTableNames()));
    }

    @GetMapping("/tables/columns")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<List<Map<String, List<DatabaseColumn>>>> getDatabaseTableColumns(
            @RequestParam("tenantId") String tenantId,
            @RequestParam("tableName") String[] tableNames) {
        return ResponseEntity.ok(databaseInfoService.getColumnsForTables(tenantId, tableNames));
    }

    @GetMapping("/columns")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<List<DatabaseColumn>> getDatabaseColumns(
            @RequestParam("tenantId") String tenantId,
            @RequestParam("tableName") String tableName) {

        List<DatabaseColumn> databaseColumns = databaseInfoService.getColumns(tenantId, tableName);

        return ResponseEntity.ok(databaseColumns);
    }
}
