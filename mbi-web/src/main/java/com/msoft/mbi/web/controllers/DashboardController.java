package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.dashboard.DashboardDTO;
import com.msoft.mbi.data.api.dtos.dashboard.DashboardItemDTO;
import com.msoft.mbi.data.services.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Dashboards", description = "Dashboards grouping analyses and graphs")
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping
    @Operation(summary = "List dashboards", description = "Lists the dashboards with their placed items")
    @ApiResponse(responseCode = "200", description = "Dashboard list",
            content = @Content(schema = @Schema(implementation = DashboardDTO.class)))
    public ResponseEntity<List<DashboardDTO>> list() {
        return ResponseEntity.ok(dashboardService.findAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get dashboard", description = "Returns one dashboard with its placed items")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Dashboard found",
                    content = @Content(schema = @Schema(implementation = DashboardDTO.class))),
            @ApiResponse(responseCode = "404", description = "Dashboard not found")
    })
    public ResponseEntity<DashboardDTO> get(
            @Parameter(description = "Dashboard ID", required = true) @PathVariable int id) {
        return ResponseEntity.ok(dashboardService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Create dashboard", description = "Creates an empty dashboard")
    @ApiResponse(responseCode = "200", description = "Dashboard created",
            content = @Content(schema = @Schema(implementation = DashboardDTO.class)))
    public ResponseEntity<DashboardDTO> create(@RequestBody DashboardDTO dto) {
        return ResponseEntity.ok(dashboardService.create(dto));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Rename dashboard", description = "Updates the dashboard name")
    @ApiResponse(responseCode = "200", description = "Dashboard updated",
            content = @Content(schema = @Schema(implementation = DashboardDTO.class)))
    public ResponseEntity<DashboardDTO> update(
            @Parameter(description = "Dashboard ID", required = true) @PathVariable int id,
            @RequestBody DashboardDTO dto) {
        return ResponseEntity.ok(dashboardService.update(id, dto));
    }

    @PutMapping("/{id}/items")
    @Operation(summary = "Save dashboard layout", description = "Replaces the placed analyses/graphs and their positions")
    @ApiResponse(responseCode = "200", description = "Layout saved",
            content = @Content(schema = @Schema(implementation = DashboardDTO.class)))
    public ResponseEntity<DashboardDTO> saveItems(
            @Parameter(description = "Dashboard ID", required = true) @PathVariable int id,
            @RequestBody List<DashboardItemDTO> items) {
        return ResponseEntity.ok(dashboardService.saveItems(id, items));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete dashboard", description = "Removes a dashboard and its layout")
    @ApiResponse(responseCode = "204", description = "Dashboard deleted")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Dashboard ID", required = true) @PathVariable int id) {
        dashboardService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/permissions")
    @Operation(summary = "Get dashboard permissions", description = "Users and groups allowed on the dashboard (admin)")
    @ApiResponse(responseCode = "200", description = "Permission list",
            content = @Content(schema = @Schema(implementation = com.msoft.mbi.data.api.dtos.dashboard.DashboardPermissionsDTO.class)))
    public ResponseEntity<com.msoft.mbi.data.api.dtos.dashboard.DashboardPermissionsDTO> getPermissions(
            @Parameter(description = "Dashboard ID", required = true) @PathVariable int id) {
        return ResponseEntity.ok(dashboardService.getPermissions(id));
    }

    @PutMapping("/{id}/permissions")
    @Operation(summary = "Save dashboard permissions", description = "Replaces the users and groups allowed on the dashboard (admin)")
    @ApiResponse(responseCode = "200", description = "Permissions saved",
            content = @Content(schema = @Schema(implementation = com.msoft.mbi.data.api.dtos.dashboard.DashboardPermissionsDTO.class)))
    public ResponseEntity<com.msoft.mbi.data.api.dtos.dashboard.DashboardPermissionsDTO> savePermissions(
            @Parameter(description = "Dashboard ID", required = true) @PathVariable int id,
            @RequestBody com.msoft.mbi.data.api.dtos.dashboard.DashboardPermissionsDTO permissions) {
        return ResponseEntity.ok(dashboardService.savePermissions(id, permissions));
    }
}
