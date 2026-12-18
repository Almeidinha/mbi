package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.indicators.ColorAlertDTO;
import com.msoft.mbi.data.services.ColorAlertService;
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

@Tag(name = "Analysis Color Alerts", description = "Manage the color-alert conditions of an analysis")
@RestController
@RequestMapping("/api/v1/analysis/{analysisId}/alerts")
@RequiredArgsConstructor
public class AnalysisAlertController {

    private final ColorAlertService colorAlertService;

    @GetMapping
    @Operation(summary = "List color alerts", description = "Lists the color-alert conditions of an analysis, ordered by sequence")
    @ApiResponse(responseCode = "200", description = "Alert list",
            content = @Content(schema = @Schema(implementation = ColorAlertDTO.class)))
    public ResponseEntity<List<ColorAlertDTO>> list(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId) {
        return ResponseEntity.ok(colorAlertService.findByAnalysisId(analysisId));
    }

    @PostMapping
    @Operation(summary = "Create color alert", description = "Creates a color-alert condition and assigns the next sequence")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Alert created",
                    content = @Content(schema = @Schema(implementation = ColorAlertDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<ColorAlertDTO> create(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @RequestBody ColorAlertDTO dto) {
        return ResponseEntity.ok(colorAlertService.create(analysisId, dto));
    }

    @PutMapping("/{sequence}")
    @Operation(summary = "Update color alert", description = "Updates an existing color-alert condition")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Alert updated",
                    content = @Content(schema = @Schema(implementation = ColorAlertDTO.class))),
            @ApiResponse(responseCode = "404", description = "Alert not found")
    })
    public ResponseEntity<ColorAlertDTO> update(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @Parameter(description = "Alert sequence", required = true) @PathVariable int sequence,
            @RequestBody ColorAlertDTO dto) {
        return ResponseEntity.ok(colorAlertService.update(analysisId, sequence, dto));
    }

    @DeleteMapping("/{sequence}")
    @Operation(summary = "Delete color alert", description = "Removes a color-alert condition")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Alert deleted"),
            @ApiResponse(responseCode = "404", description = "Alert not found")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @Parameter(description = "Alert sequence", required = true) @PathVariable int sequence) {
        colorAlertService.delete(analysisId, sequence);
        return ResponseEntity.noContent().build();
    }
}
