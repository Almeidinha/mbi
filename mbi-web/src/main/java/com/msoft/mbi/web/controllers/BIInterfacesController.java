package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.BIInterfaceActionDTO;
import com.msoft.mbi.data.api.dtos.BIInterfaceDTO;
import com.msoft.mbi.data.services.BIInterfacesService;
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

@Tag(name = "Interfaces", description = "BI interface management operations")
@RestController
@RequestMapping("/api/v1/interfaces")
@RequiredArgsConstructor
public class BIInterfacesController {

    private final BIInterfacesService biInterfacesService;

    @GetMapping("/all")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "List interfaces", description = "Retrieves a list of all BI interfaces")
    @ApiResponse(responseCode = "200", description = "Interface list",
            content = @Content(schema = @Schema(implementation = BIInterfaceDTO.class)))
    public ResponseEntity<List<BIInterfaceDTO>> getInterfaces() {
        List<BIInterfaceDTO> biInterfaceDTOS =  this.biInterfacesService.findAll();
        return ResponseEntity.ok(biInterfaceDTOS);
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Find interface by ID", description = "Retrieves a BI interface by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Interface found",
                content = @Content(schema = @Schema(implementation = BIInterfaceDTO.class))),
        @ApiResponse(responseCode = "404", description = "Interface not found")
    })
    public ResponseEntity<BIInterfaceDTO> getInterfaceById(@Parameter(description = "Interface ID", required = true) @PathVariable Integer id) {
        BIInterfaceDTO biInterfaceDTO =  this.biInterfacesService.loadInterface(id);
        return ResponseEntity.ok(biInterfaceDTO);
    }
}
