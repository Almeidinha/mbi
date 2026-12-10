package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.data.exception.BIException;
import com.msoft.mbi.data.api.data.inputs.FilterBuilderInput;
import com.msoft.mbi.data.api.dtos.filters.FiltersDTO;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import com.msoft.mbi.data.services.FiltersService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Log4j2
@Tag(name = "Filters", description = "BI filter management operations")
@RestController
@RequestMapping("/api/v1/filters")
@RequiredArgsConstructor
public class FiltersController {

    private final FiltersService filtersService;

    @GetMapping("/{indicatorId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get filters for indicator", description = "Retrieves the filters associated with an indicator")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Filters found",
                content = @Content(schema = @Schema(implementation = FiltersDTO.class))),
        @ApiResponse(responseCode = "404", description = "Indicator not found")
    })
    public ResponseEntity<FiltersDTO> getFilters(@Parameter(description = "Indicator ID", required = true) @PathVariable Integer indicatorId) throws BIException {
        FiltersDTO filtersDTO =  this.filtersService.getFiltersDTO(indicatorId);
        return ResponseEntity.ok(filtersDTO);
    }

    @PostMapping("/{indicatorId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get filters from indicator DTO", description = "Retrieves filters derived from an indicator DTO")
    @ApiResponse(responseCode = "200", description = "Filters",
            content = @Content(schema = @Schema(implementation = FiltersDTO.class)))
    public ResponseEntity<FiltersDTO> getFiltersFromInd(@Parameter(description = "Indicator ID", required = true) @PathVariable Integer indicatorId, @RequestBody(required = false) IndicatorDTO dto) throws BIException {
        FiltersDTO filtersDTO =  this.filtersService.getFiltersDTOFromDTO(indicatorId, dto);
        return ResponseEntity.ok(filtersDTO);
    }

    @PostMapping("/{indicatorId}/update")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Update indicator filters", description = "Updates the filters for an indicator")
    @ApiResponse(responseCode = "200", description = "Filters updated")
    public ResponseEntity<FiltersDTO> updateIndFilters(@Parameter(description = "Indicator ID", required = true) @PathVariable Integer indicatorId, @RequestBody FiltersDTO dto) {
        this.filtersService.updateIndFilters(indicatorId, dto);
        return ResponseEntity.status(HttpStatus.OK).build();
    }

    @PostMapping(value = "/build", produces = "application/json;charset=UTF-8", consumes = "application/json;charset=UTF-8")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Build filters", description = "Builds filters from a filter builder input")
    @ApiResponse(responseCode = "200", description = "Built filters",
            content = @Content(schema = @Schema(implementation = FiltersDTO.class)))
    public ResponseEntity<FiltersDTO> updateFilters(@RequestBody FilterBuilderInput filterBuilderInput) throws BIException {
        return ResponseEntity.ok(this.filtersService.buildFilters(filterBuilderInput));
    }

    @PostMapping(value = "/remove", produces = "application/json;charset=UTF-8", consumes = "application/json;charset=UTF-8")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Remove filter", description = "Removes a filter from a filter builder input")
    @ApiResponse(responseCode = "200", description = "Filter removed",
            content = @Content(schema = @Schema(implementation = FiltersDTO.class)))
    public ResponseEntity<FiltersDTO> removeFilter(@RequestBody FilterBuilderInput input) {
        return ResponseEntity.ok(this.filtersService.removeFilter(input));
    }
}
