package com.msoft.mbi.web.controllers;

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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Areas", description = "BI area management operations")
@RestController
@RequestMapping("/api/v1/area")
@RequiredArgsConstructor
public class BIAreaController {

    private final BIAreaService areaService;

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Find area by ID", description = "Retrieves a BI area by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area found",
                content = @Content(schema = @Schema(implementation = BIAreaEntity.class))),
        @ApiResponse(responseCode = "404", description = "Area not found")
    })
    public ResponseEntity<BIAreaEntity> getArea(@Parameter(description = "Area ID", required = true) @PathVariable("id") Integer id) {
        BIAreaEntity biArea =  this.areaService.findById(id);

        return ResponseEntity.ok(biArea);
    }

    @GetMapping("/all")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "List areas", description = "Retrieves a list of all BI areas")
    @ApiResponse(responseCode = "200", description = "Area list",
            content = @Content(schema = @Schema(implementation = BIAreaEntity.class)))
    public ResponseEntity<List<BIAreaEntity>> getAreas() {
        List<BIAreaEntity> biAreas = this.areaService.findAll();

        return ResponseEntity.ok(biAreas);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create area", description = "Creates a new BI area")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Area created",
                content = @Content(schema = @Schema(implementation = BIAreaEntity.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<BIAreaEntity> create(@RequestBody BIAreaEntity biArea){
        return ResponseEntity.ok(this.areaService.save(biArea));
    }

    @PutMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Update area", description = "Updates an existing BI area")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area updated",
                content = @Content(schema = @Schema(implementation = BIAreaEntity.class))),
        @ApiResponse(responseCode = "404", description = "Area not found")
    })
    public ResponseEntity<BIAreaEntity> update(@Parameter(description = "Area ID", required = true) @PathVariable Integer id, @RequestBody BIAreaEntity biArea){
        BIAreaEntity biAreaEntity = areaService.update(id, biArea);

        if (biAreaEntity != null) {
            return ResponseEntity.ok(biAreaEntity);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @DeleteMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Delete area", description = "Deletes a BI area by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Area deleted"),
        @ApiResponse(responseCode = "404", description = "Area not found")
    })
    public void  delete(@Parameter(description = "Area ID", required = true) @PathVariable Integer id) {
        areaService.deleteById(id);
    }
}
