package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.indicators.AnalysisChartDTO;
import com.msoft.mbi.data.services.AnalysisChartService;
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

@Tag(name = "Analysis Charts", description = "Charts configured on an analysis")
@RestController
@RequestMapping("/api/v1/analysis/{analysisId}/charts")
@RequiredArgsConstructor
public class AnalysisChartController {

    private final AnalysisChartService chartService;

    @GetMapping
    @Operation(summary = "List charts", description = "Lists the charts of an analysis")
    @ApiResponse(responseCode = "200", description = "Chart list",
            content = @Content(schema = @Schema(implementation = AnalysisChartDTO.class)))
    public ResponseEntity<List<AnalysisChartDTO>> list(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId) {
        return ResponseEntity.ok(chartService.findByAnalysisId(analysisId));
    }

    @PostMapping
    @Operation(summary = "Create chart", description = "Adds a chart to the analysis")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Chart created",
                    content = @Content(schema = @Schema(implementation = AnalysisChartDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<AnalysisChartDTO> create(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @RequestBody AnalysisChartDTO dto) {
        return ResponseEntity.ok(chartService.create(analysisId, dto));
    }

    @PutMapping("/{chartId}")
    @Operation(summary = "Update chart", description = "Updates a chart of the analysis")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Chart updated",
                    content = @Content(schema = @Schema(implementation = AnalysisChartDTO.class))),
            @ApiResponse(responseCode = "404", description = "Chart not found")
    })
    public ResponseEntity<AnalysisChartDTO> update(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @Parameter(description = "Chart ID", required = true) @PathVariable long chartId,
            @RequestBody AnalysisChartDTO dto) {
        return ResponseEntity.ok(chartService.update(analysisId, chartId, dto));
    }

    @DeleteMapping("/{chartId}")
    @Operation(summary = "Delete chart", description = "Removes a chart from the analysis")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Chart deleted"),
            @ApiResponse(responseCode = "404", description = "Chart not found")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @Parameter(description = "Chart ID", required = true) @PathVariable long chartId) {
        chartService.delete(analysisId, chartId);
        return ResponseEntity.noContent().build();
    }
}
