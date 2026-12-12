package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.BIAreaDTO;
import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.mapper.BIAreaMapper;
import com.msoft.mbi.data.services.BIAreaService;
import com.msoft.mbi.model.BIAreaEntity;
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

@Tag(name = "Areas", description = "BI area management operations")
@RestController
@RequestMapping("/api/v1/area")
@RequiredArgsConstructor
public class BIAreaController {

    private final BIAreaService areaService;
    private final BIAreaMapper areaMapper;

    @GetMapping("/{id}")
    @Operation(summary = "Find area by ID", description = "Retrieves a BI area by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area found",
                content = @Content(schema = @Schema(implementation = BIAreaDTO.class))),
        @ApiResponse(responseCode = "403", description = "Area not found or not owned by the caller's company")
    })
    public ResponseEntity<BIAreaDTO> getArea(@Parameter(description = "Area ID", required = true) @PathVariable("id") Integer id) {
        return ResponseEntity.ok(areaMapper.biEntityToDTO(this.areaService.findById(id)));
    }

    @GetMapping("/all")
    @Operation(summary = "List areas (paginated)", description = "Retrieves a paginated list of all BI areas")
    @ApiResponse(responseCode = "200", description = "Paginated area list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public ResponseEntity<PageResult<BIAreaDTO>> getAreas(Pageable pageable) {
        return ResponseEntity.ok(this.areaService.findAll(pageable));
    }

    @PostMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Create area", description = "Creates a new BI area")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Area created",
                content = @Content(schema = @Schema(implementation = BIAreaDTO.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<BIAreaDTO> create(@RequestBody BIAreaDTO biArea){
        BIAreaEntity entity = areaMapper.dtoToEntity(biArea);
        return ResponseEntity.status(HttpStatus.CREATED).body(areaMapper.biEntityToDTO(this.areaService.save(entity)));
    }

    @PutMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Update area", description = "Updates an existing BI area")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area updated",
                content = @Content(schema = @Schema(implementation = BIAreaDTO.class))),
        @ApiResponse(responseCode = "403", description = "Area not found or not owned by the caller's company")
    })
    public ResponseEntity<BIAreaDTO> update(@Parameter(description = "Area ID", required = true) @PathVariable Integer id, @RequestBody BIAreaDTO biArea){
        BIAreaEntity biAreaEntity = areaService.update(id, areaMapper.dtoToEntity(biArea));
        return ResponseEntity.ok(areaMapper.biEntityToDTO(biAreaEntity));
    }

    @DeleteMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Delete area", description = "Deletes a BI area by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area deleted"),
        @ApiResponse(responseCode = "403", description = "Area not found or not owned by the caller's company")
    })
    public void delete(@Parameter(description = "Area ID", required = true) @PathVariable Integer id) {
        areaService.deleteById(id);
    }
}
