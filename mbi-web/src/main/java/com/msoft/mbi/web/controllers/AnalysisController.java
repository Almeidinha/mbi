package com.msoft.mbi.web.controllers;

import tools.jackson.databind.node.ObjectNode;
import com.msoft.mbi.data.api.data.inputs.AnalysisInput;
import com.msoft.mbi.data.api.data.inputs.AnalysisPatch;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import com.msoft.mbi.data.services.AnalysisService;
import com.msoft.mbi.data.services.BIIndService;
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



@Tag(name = "Analysis", description = "BI analysis (indicator definition) management operations")
@RestController
@RequestMapping("/api/v1/analysis")
@RequiredArgsConstructor
public class AnalysisController {

    private final com.msoft.mbi.data.security.AccessPolicy access;
    private final AnalysisService analysisService;
    private final BIIndService indService;
    private final com.msoft.mbi.data.services.FieldValuesService fieldValuesService;

    @GetMapping("/{id}/field/{fieldId}/values")
    @Operation(summary = "Distinct field values", description = "Distinct non-null values of an analysis field, optionally filtered by a search term")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Value list"),
        @ApiResponse(responseCode = "404", description = "Analysis field not found")
    })
    public ResponseEntity<java.util.List<String>> getFieldValues(
            @Parameter(description = "Analysis ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Field ID", required = true) @PathVariable Integer fieldId,
            @Parameter(description = "Optional search term") @RequestParam(required = false) String search,
            @Parameter(description = "Maximum number of values (default 50, max 200)") @RequestParam(required = false) Integer limit) {
        return ResponseEntity.ok(fieldValuesService.findDistinctValues(id, fieldId, search, limit));
    }

    @PostMapping("/new")
    @Operation(summary = "Create analysis", description = "Creates a new BI analysis (indicator definition)")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Analysis created",
                content = @Content(schema = @Schema(implementation = IndicatorDTO.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<IndicatorDTO> createAnalysis(@RequestBody AnalysisInput analysisInput) {
        IndicatorDTO result = analysisService.createAnalysis(analysisInput, analysisInput.getConnectionId());
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Edit analysis", description = "Updates an existing BI analysis")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis updated",
                content = @Content(schema = @Schema(implementation = IndicatorDTO.class))),
        @ApiResponse(responseCode = "404", description = "Analysis not found")
    })
    public ResponseEntity<IndicatorDTO> editAnalysis(@Parameter(description = "Analysis ID", required = true) @PathVariable Integer id, @RequestBody AnalysisInput analysisInput) {
        // updateAnalysis throws when absent or unauthorized; there is no null case to branch on.
        return ResponseEntity.ok(this.analysisService.updateAnalysis(analysisInput, id));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Find analysis by ID", description = "Retrieves a BI analysis by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis found",
                content = @Content(schema = @Schema(implementation = IndicatorDTO.class))),
        @ApiResponse(responseCode = "404", description = "Analysis not found")
    })
    public ResponseEntity<IndicatorDTO> getAnalysis(@Parameter(description = "Analysis ID", required = true) @PathVariable Integer id) {
        IndicatorDTO biIndEntity = this.indService.getBIIndLogicDTO(id);

        if (biIndEntity != null) {
            return ResponseEntity.ok(biIndEntity);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete analysis", description = "Deletes a BI analysis and its dependent grants/restrictions. Requires administrator and write access.")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis deleted"),
        @ApiResponse(responseCode = "403", description = "Access denied"),
        @ApiResponse(responseCode = "404", description = "Analysis not found"),
        @ApiResponse(responseCode = "409", description = "Analysis is referenced by other records", content = @Content)
    })
    public void deleteAnalysis(@Parameter(description = "Analysis ID", required = true) @PathVariable Integer id) {
        this.indService.deleteById(id);
    }

    @GetMapping("/{id}/table")
    @Operation(summary = "Get analysis table as JSON", description = "Executes the analysis query and returns the result table as JSON")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis table JSON",
                content = @Content(schema = @Schema(type = "object", description = "Report table JSON"))),
        @ApiResponse(responseCode = "404", description = "Analysis not found")
    })
    public ResponseEntity<Object> getJsonTable(@Parameter(description = "Analysis ID", required = true) @PathVariable Integer id,
                                               @Parameter(description = "Page (0-based); omit for the full table") @RequestParam(required = false) Integer page,
                                               @Parameter(description = "Page size; omit for the full table") @RequestParam(required = false) Integer size,
                                               @Parameter(description = "Evict the cached table and re-run the analysis") @RequestParam(required = false, defaultValue = "false") boolean refresh) {
        IndicatorDTO dto = this.indService.getBIIndLogicDTO(id);

        ObjectNode table = this.analysisService.getTableAsJson(dto, page, size, refresh);

        if (table != null) {
            return ResponseEntity.ok(table);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Partially update analysis settings", description = "Updates settings that do not require re-executing the analysis")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis updated",
                content = @Content(schema = @Schema(implementation = IndicatorDTO.class))),
        @ApiResponse(responseCode = "404", description = "Analysis not found")
    })
    public ResponseEntity<IndicatorDTO> patchAnalysis(@Parameter(description = "Analysis ID", required = true) @PathVariable Integer id,
                                                      @RequestBody AnalysisPatch patch) {
        return ResponseEntity.ok(this.analysisService.patchAnalysis(id, patch));
    }

    @PostMapping("/{id}/expression/validate")
    @Operation(summary = "Validate a calculated expression", description = "Parses an expression against the analysis fields and returns the referenced fields or the error")
    @ApiResponse(responseCode = "200", description = "Validation result",
            content = @Content(schema = @Schema(implementation = com.msoft.mbi.data.api.dtos.ExpressionValidationDTO.class)))
    public ResponseEntity<com.msoft.mbi.data.api.dtos.ExpressionValidationDTO> validateExpression(
            @Parameter(description = "Analysis ID", required = true) @PathVariable Integer id,
            @RequestBody com.msoft.mbi.data.api.data.inputs.ExpressionInput input) {
        return ResponseEntity.ok(this.analysisService.validateExpression(id, input.expression()));
    }

    @PostMapping("/validate")    @Operation(summary = "Validate analysis", description = "Validates the current analysis configuration without executing it")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Analysis is valid"),
        @ApiResponse(responseCode = "400", description = "Analysis has configuration errors")
    })
    public ResponseEntity<Void> validateAnalysis(@RequestBody com.msoft.mbi.data.api.dtos.AnalysisValidateDTO dto) {
        this.analysisService.validateAnalysis(dto);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/table")
    @Operation(summary = "Get analysis table as JSON from DTO", description = "Executes an analysis table query from a provided IndicatorDTO")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis table JSON",
                content = @Content(schema = @Schema(type = "object", description = "Report table JSON"))),
        @ApiResponse(responseCode = "404", description = "Analysis not found")
    })
    public ResponseEntity<Object> getJsonTableFromInd(@Parameter(description = "Analysis ID", required = true) @PathVariable Integer id,
                                                      @RequestBody(required = false) IndicatorDTO dto) {
        if (dto != null) {
            access.requireAdmin();
            access.requireIndicator(id, true);
            if (!java.util.Objects.equals(dto.getCode(), id)) throw new IllegalArgumentException("Indicator id must match the URL");
        } else {
            dto = this.indService.getBIIndLogicDTO(id);
        }

        ObjectNode table = this.analysisService.getTableAsJson(dto);

        if (table != null) {
            return ResponseEntity.ok(table);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

}
