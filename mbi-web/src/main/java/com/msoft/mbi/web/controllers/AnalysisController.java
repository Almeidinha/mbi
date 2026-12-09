package com.msoft.mbi.web.controllers;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.msoft.mbi.data.api.data.inputs.AnalysisInput;
import com.msoft.mbi.data.api.dtos.indicators.IndicatorDTO;
import com.msoft.mbi.data.services.AnalysisService;
import com.msoft.mbi.data.services.BIIndService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;



@RestController
@RequestMapping("/api/v1/analysis")
@RequiredArgsConstructor
public class AnalysisController {

    private final com.msoft.mbi.data.security.AccessPolicy access;
    private final AnalysisService analysisService;
    private final BIIndService indService;

    @PostMapping("/new")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<IndicatorDTO> createAnalysis(@RequestBody AnalysisInput analysisInput) {
        IndicatorDTO result = analysisService.createAnalysis(analysisInput, analysisInput.getConnectionId());
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<IndicatorDTO> editAnalysis(@PathVariable Integer id, @RequestBody AnalysisInput analysisInput) {
        IndicatorDTO biIndEntity = this.analysisService.updateAnalysis(analysisInput, id);

        if (biIndEntity != null) {
            return ResponseEntity.ok(biIndEntity);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<IndicatorDTO> getAnalysis(@PathVariable Integer id) {
        IndicatorDTO biIndEntity = this.indService.getBIIndLogicDTO(id);

        if (biIndEntity != null) {
            return ResponseEntity.ok(biIndEntity);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @GetMapping("/{id}/table")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<ObjectNode> getJsonTable(@PathVariable Integer id) {
        IndicatorDTO dto = this.indService.getBIIndLogicDTO(id);

        ObjectNode table = this.analysisService.getTableAsJson(dto);

        if (table != null) {
            return ResponseEntity.ok(table);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @PostMapping("/{id}/table")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<ObjectNode> getJsonTableFromInd(@PathVariable Integer id, @RequestBody(required = false) IndicatorDTO dto) {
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
