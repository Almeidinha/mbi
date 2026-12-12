package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.indicators.BIIndInfoDTO;
import com.msoft.mbi.data.api.dtos.indicators.BIIndSummary;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import com.msoft.mbi.data.services.BIIndService;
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

@Tag(name = "Indicators", description = "Indicator (BI analysis) management operations")
@RestController
@RequestMapping("/api/v1/indicator")
@RequiredArgsConstructor
public class BIIndicatorController {

    private final BIIndService indService;

    @GetMapping("/list")
    @Operation(summary = "List indicators", description = "Retrieves a paginated list of indicators visible to the current user")
    @ApiResponse(responseCode = "200", description = "Paginated indicator list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public ResponseEntity<PageResult<BIIndInfoDTO>> getIndInfoDtoList(Pageable pageable) {
        return ResponseEntity.ok(this.indService.findAllDTOs(pageable));
    }

    @GetMapping("/dto/list")
    @Operation(summary = "List indicator DTOs", description = "Retrieves a list of indicator logic DTOs")
    @ApiResponse(responseCode = "200", description = "Indicator DTO list",
            content = @Content(schema = @Schema(implementation = IndicatorDTO.class)))
    public ResponseEntity<List<IndicatorDTO>> getIndLogicDTOList() {
        return ResponseEntity.ok(this.indService.findAllBIIndLogicDTOs());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Find indicator by ID", description = "Retrieves an indicator by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Indicator found",
                content = @Content(schema = @Schema(implementation = BIIndInfoDTO.class))),
        @ApiResponse(responseCode = "404", description = "Indicator not found")
    })
    public ResponseEntity<BIIndInfoDTO> getIndInfoDto(@Parameter(description = "Indicator ID", required = true) @PathVariable Integer id) {
        BIIndInfoDTO dto = this.indService.getBIIndDTO(id);
        if (dto == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(dto);
    }

    @GetMapping("/dto/{id}")
    @Operation(summary = "Find indicator logic DTO by ID", description = "Retrieves an indicator logic DTO by its ID")
    @ApiResponse(responseCode = "200", description = "Indicator logic DTO",
            content = @Content(schema = @Schema(implementation = IndicatorDTO.class)))
    public ResponseEntity<IndicatorDTO> getIndLogicDto(@Parameter(description = "Indicator ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(this.indService.getBIIndLogicDTO(id));
    }

    @PostMapping("/{id}/sequence/{hasSequence}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Change sequence flag", description = "Toggles the uses_sequence flag on an indicator")
    public void changeSequence(@Parameter(description = "Indicator ID", required = true) @PathVariable Integer id,
                               @Parameter(description = "Whether the indicator uses a sequence", required = true) @PathVariable boolean hasSequence) {
        this.indService.changeSequence(id, hasSequence);
    }

    /** @deprecated Mutating via GET; use POST. Retained for existing clients. */
    @Deprecated
    @GetMapping("/{id}/sequence/{hasSequence}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Change sequence flag (deprecated)", description = "Deprecated GET form of the sequence change; use POST.",
            deprecated = true)
    public void changeSequenceLegacy(@PathVariable Integer id, @PathVariable boolean hasSequence) {
        this.indService.changeSequence(id, hasSequence);
    }

    @GetMapping("/description/list")
    @Operation(summary = "List indicator descriptions", description = "Retrieves a list of indicator descriptions with area information")
    @ApiResponse(responseCode = "200", description = "Indicator description list",
            content = @Content(schema = @Schema(implementation = BIIndInfoDTO.class)))
    public ResponseEntity<List<BIIndInfoDTO>> getIndicatorListDescription() {
        List<BIIndInfoDTO> result = this.indService.getIndicatorListDescription();
        if (result == null || result.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/summary/list")
    @Operation(summary = "List indicator summaries", description = "Retrieves a list of indicator summaries")
    @ApiResponse(responseCode = "200", description = "Indicator summary list",
            content = @Content(schema = @Schema(implementation = BIIndSummary.class)))
    public ResponseEntity<List<BIIndSummary>> getBiSummary() {
        List<BIIndSummary> result = this.indService.getBiSummary();
        if (result == null || result.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/summary/test")
    @Operation(summary = "List indicator summaries (test)", description = "Retrieves a list of indicator summaries (test endpoint)")
    @ApiResponse(responseCode = "200", description = "Indicator summary list",
            content = @Content(schema = @Schema(implementation = BIIndSummary.class)))
    public ResponseEntity<List<BIIndSummary>> getBiSummaryTest() {
        List<BIIndSummary> result = this.indService.findAllProjectedBy();
        if (result == null || result.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(result);
    }
}
