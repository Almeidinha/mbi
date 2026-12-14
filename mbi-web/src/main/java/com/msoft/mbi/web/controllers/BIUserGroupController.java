package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.user.BIUserGroupDTO;
import com.msoft.mbi.data.services.BIUserGroupService;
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

@Tag(name = "User Groups", description = "User group management operations")
@RestController
@RequestMapping("/api/v1/group")
@RequiredArgsConstructor
public class BIUserGroupController {

    private final BIUserGroupService userGroupService;
    private final com.msoft.mbi.data.services.PermissionService permissionService;


    @GetMapping("/{id}")
    @Operation(summary = "Find user group by ID", description = "Retrieves a user group by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User group found",
                content = @Content(schema = @Schema(implementation = BIUserGroupDTO.class))),
        @ApiResponse(responseCode = "404", description = "User group not found")
    })
    public ResponseEntity<BIUserGroupDTO> getUserGroup(@Parameter(description = "User group ID", required = true) @PathVariable("id") Integer id) {
        BIUserGroupDTO userGroupDTO =  this.userGroupService.findById(id);

        return ResponseEntity.ok(userGroupDTO);
    }

    @GetMapping("/all")
    @Operation(summary = "List user groups", description = "Retrieves a paginated list of user groups for the current company")
    @ApiResponse(responseCode = "200", description = "Paginated user group list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public ResponseEntity<PageResult<BIUserGroupDTO>> getUserGroup(Pageable pageable) {
        PageResult<BIUserGroupDTO> userGroupDTO = this.userGroupService.findByBiCompanies(pageable);
        return ResponseEntity.ok(userGroupDTO);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Create user group", description = "Creates a new user group")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "User group created",
                content = @Content(schema = @Schema(implementation = BIUserGroupDTO.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public BIUserGroupDTO create(@RequestBody BIUserGroupDTO userGroupDTO){
        return this.userGroupService.save(userGroupDTO);
    }

    @PutMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Update user group", description = "Updates an existing user group")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User group updated",
                content = @Content(schema = @Schema(implementation = BIUserGroupDTO.class))),
        @ApiResponse(responseCode = "404", description = "User group not found")
    })
    public BIUserGroupDTO update(@Parameter(description = "User group ID", required = true) @PathVariable Integer id, @RequestBody BIUserGroupDTO userGroupDTO){
        return userGroupService.update(id, userGroupDTO);
    }

    @PatchMapping({"/{id}/interface/{interfaceId}"})
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Update group interface permission", description = "Sets the permission level (action-weight bitmask) for a user group on an interface")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Permission updated"),
        @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<Void> updateInterfacePermission(
            @Parameter(description = "User group ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Interface ID", required = true) @PathVariable Integer interfaceId,
            @RequestBody com.msoft.mbi.data.api.dtos.PermissionLevelDTO body) {
        permissionService.updateGroupInterfacePermission(id, interfaceId, body.permissionLevel());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Delete user group", description = "Deletes a user group by its ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User group deleted"),
        @ApiResponse(responseCode = "404", description = "User group not found")
    })
    public void  delete(@Parameter(description = "User group ID", required = true) @PathVariable Integer id) {
        userGroupService.deleteById(id);
    }

}
