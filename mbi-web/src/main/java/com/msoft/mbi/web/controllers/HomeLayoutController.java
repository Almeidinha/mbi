package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.HomeLayoutDTO;
import com.msoft.mbi.data.services.HomeLayoutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Home", description = "Company-wide home page layout")
@RestController
@RequestMapping("/api/v1/home")
@RequiredArgsConstructor
public class HomeLayoutController {

    private final HomeLayoutService homeLayoutService;

    @GetMapping("/layout")
    @Operation(summary = "Get home layout", description = "Returns the company's home page layout (204 when none is configured)")
    @ApiResponse(responseCode = "200", description = "Layout",
            content = @Content(schema = @Schema(implementation = HomeLayoutDTO.class)))
    public ResponseEntity<HomeLayoutDTO> getLayout() {
        HomeLayoutDTO dto = homeLayoutService.getLayout();
        return dto == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(dto);
    }

    @PutMapping("/layout")
    @Operation(summary = "Save home layout", description = "Saves the company-wide home layout (admin only)")
    @ApiResponse(responseCode = "204", description = "Saved")
    public ResponseEntity<Void> saveLayout(@RequestBody HomeLayoutDTO dto) {
        homeLayoutService.saveLayout(dto);
        return ResponseEntity.noContent().build();
    }
}
