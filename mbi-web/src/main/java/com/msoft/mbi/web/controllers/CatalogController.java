package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.BIAreaDTO;
import com.msoft.mbi.data.api.dtos.BITenantDTO;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.indicators.BIIndInfoDTO;
import com.msoft.mbi.data.api.dtos.user.*;
import com.msoft.mbi.data.services.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Catalog", description = "Paginated catalog endpoints for indicators, users, groups, areas, and connections")
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CatalogController {
    private final CatalogService catalogs;

    @GetMapping("/indicator/page")
    @Operation(summary = "List indicators (paginated)", description = "Retrieves a paginated list of indicators from the catalog")
    @ApiResponse(responseCode = "200", description = "Paginated indicator list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public PageResult<BIIndInfoDTO> indicators(@Parameter(description = "Page number (0-based)", example = "0") @RequestParam(defaultValue = "0") int page,
                                               @Parameter(description = "Page size", example = "25") @RequestParam(defaultValue = "25") int size) {
        return catalogs.indicators(page, size);
    }
    @GetMapping("/user/page")
    @Operation(summary = "List users (paginated)", description = "Retrieves a paginated list of users from the catalog")
    @ApiResponse(responseCode = "200", description = "Paginated user list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public PageResult<BIUserDTO> users(@Parameter(description = "Page number (0-based)", example = "0") @RequestParam(defaultValue = "0") int page,
                                       @Parameter(description = "Page size", example = "25") @RequestParam(defaultValue = "25") int size) {
        return catalogs.users(page, size);
    }
    @GetMapping("/group/page")
    @Operation(summary = "List groups (paginated)", description = "Retrieves a paginated list of user groups from the catalog")
    @ApiResponse(responseCode = "200", description = "Paginated group list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public PageResult<BIUserGroupDTO> groups(@Parameter(description = "Page number (0-based)", example = "0") @RequestParam(defaultValue = "0") int page,
                                             @Parameter(description = "Page size", example = "25") @RequestParam(defaultValue = "25") int size) {
        return catalogs.groups(page, size);
    }
    @GetMapping("/area/page")
    @Operation(summary = "List areas (paginated)", description = "Retrieves a paginated list of areas from the catalog")
    @ApiResponse(responseCode = "200", description = "Paginated area list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public PageResult<BIAreaDTO> areas(@Parameter(description = "Page number (0-based)", example = "0") @RequestParam(defaultValue = "0") int page,
                                       @Parameter(description = "Page size", example = "25") @RequestParam(defaultValue = "25") int size) {
        return catalogs.areas(page, size);
    }
    @GetMapping("/connection/page")
    @Operation(summary = "List connections (paginated)", description = "Retrieves a paginated list of connections from the catalog")
    @ApiResponse(responseCode = "200", description = "Paginated connection list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public PageResult<BITenantDTO> connections(@Parameter(description = "Page number (0-based)", example = "0") @RequestParam(defaultValue = "0") int page,
                                               @Parameter(description = "Page size", example = "25") @RequestParam(defaultValue = "25") int size) {
        return catalogs.connections(page, size);
    }
}
