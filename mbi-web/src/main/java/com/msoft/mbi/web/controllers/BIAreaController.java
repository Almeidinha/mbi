package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.BIAreaDTO;
import com.msoft.mbi.data.api.dtos.PageResult;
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

import java.util.List;
import java.util.stream.Collectors;

@Tag(name = "Areas", description = "BI area management operations")
@RestController
@RequestMapping("/api/v1/area")
@RequiredArgsConstructor
public class BIAreaController {

    private final BIAreaService areaService;

    @GetMapping("/{id}")
    @Operation(summary = "Find area by ID", description = "Retrieves a BI area by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area found",
                content = @Content(schema = @Schema(implementation = BIAreaDTO.class))),
        @ApiResponse(responseCode = "404", description = "Area not found")
    })
    public ResponseEntity<BIAreaDTO> getArea(@Parameter(description = "Area ID", required = true) @PathVariable("id") Integer id) {
        BIAreaEntity biArea = this.areaService.findById(id);
        return ResponseEntity.ok(toDto(biArea));
    }

    @GetMapping("/all")
    @Operation(summary = "List areas (paginated)", description = "Retrieves a paginated list of all BI areas")
    @ApiResponse(responseCode = "200", description = "Paginated area list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public ResponseEntity<PageResult<BIAreaDTO>> getAreas(Pageable pageable) {
        return ResponseEntity.ok(this.areaService.findAll(pageable));
    }

    @PostMapping
    @Operation(summary = "Create area", description = "Creates a new BI area")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Area created",
                content = @Content(schema = @Schema(implementation = BIAreaDTO.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<BIAreaDTO> create(@RequestBody BIAreaDTO biArea){
        BIAreaEntity entity = toEntity(biArea);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(this.areaService.save(entity)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update area", description = "Updates an existing BI area")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area updated",
                content = @Content(schema = @Schema(implementation = BIAreaDTO.class))),
        @ApiResponse(responseCode = "404", description = "Area not found")
    })
    public ResponseEntity<BIAreaDTO> update(@Parameter(description = "Area ID", required = true) @PathVariable Integer id, @RequestBody BIAreaDTO biArea){
        BIAreaEntity entity = toEntity(biArea);
        BIAreaEntity biAreaEntity = areaService.update(id, entity);

        if (biAreaEntity != null) {
            return ResponseEntity.ok(toDto(biAreaEntity));
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete area", description = "Deletes a BI area by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area deleted"),
        @ApiResponse(responseCode = "404", description = "Area not found")
    })
    public void delete(@Parameter(description = "Area ID", required = true) @PathVariable Integer id) {
        areaService.deleteById(id);
    }

    private BIAreaDTO toDto(BIAreaEntity entity) {
        if (entity == null) return null;
        return new BIAreaDTO(
                entity.getId(),
                entity.getVersion() == null ? null : entity.getVersion().intValue(),
                entity.getCompanyId(),
                entity.getDescription()
        );
    }

    private BIAreaEntity toEntity(BIAreaDTO dto) {
        if (dto == null) return null;
        BIAreaEntity entity = new BIAreaEntity();
        entity.setId(dto.getId());
        entity.setVersion(dto.getVersion() == null ? null : dto.getVersion().longValue());
        entity.setCompanyId(dto.getCompanyId());
        entity.setDescription(dto.getDescription());
        return entity;
    }
}
