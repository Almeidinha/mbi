package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.services.BIUserIndService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "User Indicators", description = "User-indicator grant management operations")
@RestController
@RequestMapping("/api/v1/user-ind")
@RequiredArgsConstructor
public class BIUserIndController {

    private final BIUserIndService biUserIndService;

    @PostMapping("toggle-favorite/{userId}/{indicatorId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Toggle favorite flag", description = "Toggles the favorite flag for a user-indicator grant")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Favorite toggled"),
        @ApiResponse(responseCode = "404", description = "User or indicator not found")
    })
    public void toggleIsFavorite(@Parameter(description = "User ID", required = true) @PathVariable Integer userId,
                                 @Parameter(description = "Indicator ID", required = true) @PathVariable Integer indicatorId){
        this.biUserIndService.toggleIsFavorite(userId, indicatorId);
    }

    @PostMapping("toggle-can-change/{userId}/{indicatorId}")
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Toggle can-change flag", description = "Toggles the can_change flag for a user-indicator grant")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Can-change toggled"),
        @ApiResponse(responseCode = "404", description = "User or indicator not found")
    })
    public void toggleIsCanChange(@Parameter(description = "User ID", required = true) @PathVariable Integer userId,
                                  @Parameter(description = "Indicator ID", required = true) @PathVariable Integer indicatorId){
        this.biUserIndService.toggleIsCanChange(userId, indicatorId);
    }
}
