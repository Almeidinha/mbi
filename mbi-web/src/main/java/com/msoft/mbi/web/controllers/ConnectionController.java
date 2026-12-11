package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.BITenantDTO;
import com.msoft.mbi.data.api.dtos.ConnectionListDTO;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.mapper.BITenantMapper;
import com.msoft.mbi.data.services.BITenantService;
import com.msoft.mbi.model.BITenantEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "Connections", description = "Reporting database connection (tenant) management operations")
@RestController
@RequestMapping("/api/v1/connection")
@RequiredArgsConstructor
public class ConnectionController {

    private final BITenantService biTenantService;
    private final BITenantMapper tenantMapper;

    @GetMapping("/list")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "List connections", description = "Retrieves a paginated list of database connections for the current company")
    @ApiResponse(responseCode = "200", description = "Paginated connection list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public ResponseEntity<PageResult<BITenantDTO>> getConnections(Pageable pageable) {
        return ResponseEntity.ok(biTenantService.findAll(pageable));
    }

    @GetMapping("/options")
    @Operation(summary = "List connection options (compact view)", description = "Retrieves a compact list of connections for pickers/dropdowns")
    @ApiResponse(responseCode = "200", description = "Compact connection list",
            content = @Content(schema = @Schema(implementation = ConnectionListDTO.class)))
    public ResponseEntity<java.util.List<ConnectionListDTO>> getConnectionOptions() {
        return ResponseEntity.ok(biTenantService.findAllOptions());
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Find connection by ID", description = "Retrieves a database connection by its UUID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Connection found",
                content = @Content(schema = @Schema(implementation = BITenantDTO.class))),
        @ApiResponse(responseCode = "404", description = "Connection not found")
    })
    public ResponseEntity<BITenantDTO> getConnection(@Parameter(description = "Connection UUID", required = true) @PathVariable("id") String id) {
        BITenantEntity entity = biTenantService.findById(UUID.fromString(id));
        if (entity != null) {
            return ResponseEntity.ok(tenantMapper.biEntityToDTO(entity));
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create connection", description = "Creates a new database connection")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Connection created",
                content = @Content(schema = @Schema(implementation = BITenantDTO.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<BITenantDTO> create(@RequestBody BITenantDTO biTenant){
        return ResponseEntity.ok(biTenantService.save(biTenant));
    }

    @PutMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Update connection", description = "Updates an existing database connection")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Connection updated",
                content = @Content(schema = @Schema(implementation = BITenantDTO.class))),
        @ApiResponse(responseCode = "404", description = "Connection not found")
    })
    public ResponseEntity<BITenantDTO> update(@Parameter(description = "Connection UUID", required = true) @PathVariable String id, @RequestBody BITenantDTO biTenant){
        BITenantDTO update = biTenantService.update(UUID.fromString(id), biTenant);
        if (update != null) {
            return ResponseEntity.ok(update);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

    }

    @PatchMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Patch connection", description = "Partially updates an existing database connection")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Connection patched",
                content = @Content(schema = @Schema(implementation = BITenantDTO.class))),
        @ApiResponse(responseCode = "404", description = "Connection not found")
    })
    public ResponseEntity<BITenantDTO> patch(@Parameter(description = "Connection UUID", required = true) @PathVariable String id, @RequestBody BITenantDTO biTenant){
        BITenantDTO patch = biTenantService.patch(UUID.fromString(id), biTenant);
        if (patch != null) {
            return ResponseEntity.ok(patch);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @DeleteMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Delete connection", description = "Deletes a database connection by its UUID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Connection deleted"),
        @ApiResponse(responseCode = "404", description = "Connection not found"),
        @ApiResponse(responseCode = "409", description = "Connection is in use")
    })
    public void  delete(@Parameter(description = "Connection UUID", required = true) @PathVariable String id) {
        biTenantService.deleteById(UUID.fromString(id));
    }
}
