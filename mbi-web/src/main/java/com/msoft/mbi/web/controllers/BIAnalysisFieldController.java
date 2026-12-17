package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.indicators.FieldListDTO;
import com.msoft.mbi.data.api.dtos.indicators.entities.BIAnalysisFieldDTO;
import com.msoft.mbi.data.api.dtos.indicators.entities.BIAnalysisFieldPatchDTO;
import com.msoft.mbi.data.services.BIAnalysisFieldService;
import com.msoft.mbi.model.BiAnalysisFieldId;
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

import java.util.List;

@Tag(name = "Analysis Fields", description = "BI analysis field management operations")
@RestController
@RequestMapping("/api/v1/field")
@RequiredArgsConstructor
public class BIAnalysisFieldController {

    private final BIAnalysisFieldService fieldService;

    @GetMapping("/list/{indicatorId}")
    @Operation(summary = "List analysis fields by indicator", description = "Retrieves a compact list of fields for an indicator, ordered by visualization sequence")
    @ApiResponse(responseCode = "200", description = "Compact field list",
            content = @Content(schema = @Schema(implementation = FieldListDTO.class)))
    public ResponseEntity<List<FieldListDTO>> getFieldList(
            @Parameter(description = "Indicator ID", required = true) @PathVariable("indicatorId") Integer indicatorId) {
        return ResponseEntity.ok(this.fieldService.findListDtoByIndicatorId(indicatorId));
    }

    @GetMapping("{indicatorId}/{fieldId}")
    @Operation(summary = "Find analysis field by IDs", description = "Retrieves an analysis field by indicator ID and field ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis field found",
                content = @Content(schema = @Schema(implementation = BIAnalysisFieldDTO.class))),
        @ApiResponse(responseCode = "404", description = "Analysis field not found")
    })
    public ResponseEntity<BIAnalysisFieldDTO> getFieldDto(
            @Parameter(description = "Indicator ID", required = true) @PathVariable("indicatorId") Integer indicatorId,
            @Parameter(description = "Field ID", required = true) @PathVariable("fieldId") Integer fieldId)
    {
        BiAnalysisFieldId id = BiAnalysisFieldId.builder().indicatorId(indicatorId).fieldId(fieldId).build();
        BIAnalysisFieldDTO dto =  this.fieldService.findDtoById(id);

        return ResponseEntity.ok(dto);
    }

    @PostMapping
    @Operation(summary = "Create analysis field", description = "Creates a new analysis field")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Analysis field created",
                content = @Content(schema = @Schema(implementation = BIAnalysisFieldDTO.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<BIAnalysisFieldDTO> create(@RequestBody BIAnalysisFieldDTO dto){
        return ResponseEntity.ok(this.fieldService.saveDto(dto));
    }

    @PutMapping
    @Operation(summary = "Update analysis field", description = "Updates an existing analysis field")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis field updated",
                content = @Content(schema = @Schema(implementation = BIAnalysisFieldDTO.class))),
        @ApiResponse(responseCode = "404", description = "Analysis field not found")
    })
    public ResponseEntity<BIAnalysisFieldDTO> updateField(@RequestBody BIAnalysisFieldDTO dto){
        BIAnalysisFieldDTO updatedDto = fieldService.updateDto(dto);

        if (updatedDto != null) {
            return ResponseEntity.ok(updatedDto);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @PatchMapping
    @Operation(summary = "Partially update analysis field", description = "Applies only the provided properties of an analysis field")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis field updated",
                content = @Content(schema = @Schema(implementation = BIAnalysisFieldDTO.class))),
        @ApiResponse(responseCode = "404", description = "Analysis field not found")
    })
    public ResponseEntity<BIAnalysisFieldDTO> patchField(@RequestBody BIAnalysisFieldPatchDTO dto){
        BIAnalysisFieldDTO updatedDto = fieldService.patchDto(dto);

        if (updatedDto != null) {
            return ResponseEntity.ok(updatedDto);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @PutMapping({"/list"})
    @Operation(summary = "Update analysis field list", description = "Updates a list of analysis fields")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Analysis fields updated",
                content = @Content(schema = @Schema(implementation = BIAnalysisFieldDTO.class))),
        @ApiResponse(responseCode = "404", description = "No fields updated")
    })
    public ResponseEntity<List<BIAnalysisFieldDTO>> updateFieldList(@RequestBody List<BIAnalysisFieldDTO> dtos){
        List<BIAnalysisFieldDTO> updatedDtos = fieldService.updateDtoList(dtos);

        if (updatedDtos != null && !updatedDtos.isEmpty()) {
            return ResponseEntity.ok(updatedDtos);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

}
