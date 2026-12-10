package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.BIInterfaceActionDTO;
import com.msoft.mbi.data.services.BIInterfaceActionService;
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

@Tag(name = "Interface Actions", description = "BI interface action management operations")
@RestController
@RequestMapping("/api/v1/interface")
@RequiredArgsConstructor
public class BIInterfaceActionController {

    private final BIInterfaceActionService biInterfaceActionService;

    @GetMapping("/actions/{id}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Get interface actions", description = "Retrieves the interface actions for a given interface ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Interface actions",
                content = @Content(schema = @Schema(implementation = BIInterfaceActionDTO.class))),
        @ApiResponse(responseCode = "404", description = "Interface not found")
    })
    public ResponseEntity<List<BIInterfaceActionDTO>> getInterfaceActions(@Parameter(description = "Interface ID", required = true) @PathVariable("id") Integer id) {
        List<BIInterfaceActionDTO> biInterfaceActionDTOS =  this.biInterfaceActionService.loadInterfaceActions(id);
        return ResponseEntity.ok(biInterfaceActionDTOS);
    }

}
