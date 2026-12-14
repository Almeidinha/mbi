package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.dtos.PageResult;
import com.msoft.mbi.data.api.dtos.user.BIUserDTO;
import com.msoft.mbi.data.api.dtos.user.BIUserSummary;
import com.msoft.mbi.data.api.dtos.user.UserListDTO;
import com.msoft.mbi.data.services.BIUserService;
import com.msoft.mbi.data.services.UserService;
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
import java.util.Optional;

@Tag(name = "Users", description = "User management operations")
@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
public class BIUserController {

    private final BIUserService biUserService;
    private final UserService userService;
    private final com.msoft.mbi.data.services.PermissionService permissionService;

    @GetMapping("/email/")
    @Operation(summary = "Find user by email", description = "Retrieves a user by their email address")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User found",
                content = @Content(schema = @Schema(implementation = BIUserDTO.class))),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<BIUserDTO> getUserByMail(@Parameter(description = "User email", required = true) @RequestParam("email") String email) {
        BIUserDTO biUserDTO =  this.biUserService.findByEmail(email);

        if (biUserDTO != null) {
            return ResponseEntity.ok(biUserDTO);
        }

        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @GetMapping("/summary/email")
    @Operation(summary = "Get user summary by email", description = "Retrieves a user summary by email address")
    public ResponseEntity<BIUserSummary> getUserSummaryByMail(@RequestParam("email") String email) {
        Optional<BIUserSummary> biUserSummary =  this.userService.findUserSummaryByEmail(email);
        return biUserSummary.map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Find user by ID", description = "Retrieves a user by their ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User found",
                content = @Content(schema = @Schema(implementation = BIUserDTO.class))),
        @ApiResponse(responseCode = "403", description = "User not found or not owned by the caller's company")
    })
    public ResponseEntity<BIUserDTO> getUserById(@Parameter(description = "User ID", required = true) @PathVariable("id") Integer id) {
        // findById throws when absent or foreign; there is no null case to branch on.
        return ResponseEntity.ok(this.biUserService.findById(id));
    }

    @GetMapping("/all")
    @Operation(summary = "List all users", description = "Retrieves a paginated list of users for the current company")
    @ApiResponse(responseCode = "200", description = "Paginated user list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public ResponseEntity<PageResult<BIUserDTO>> getUserList(Pageable pageable) {
        PageResult<BIUserDTO> biUserDTO =  this.biUserService.findAll(pageable);
        return ResponseEntity.ok(biUserDTO);
    }

    @GetMapping("/list")
    @Operation(summary = "List users (compact view)", description = "Retrieves a paginated compact list of users for the current company")
    @ApiResponse(responseCode = "200", description = "Paginated compact user list",
            content = @Content(schema = @Schema(implementation = PageResult.class)))
    public ResponseEntity<PageResult<UserListDTO>> getUserListView(Pageable pageable) {
        return ResponseEntity.ok(this.biUserService.findAllList(pageable));
    }

    @PostMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Create user", description = "Creates a new user")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "User created",
                content = @Content(schema = @Schema(implementation = BIUserDTO.class))),
        @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<BIUserDTO> create(@RequestBody BIUserDTO userDTO){
        return ResponseEntity.ok(biUserService.save(userDTO));
    }

    @PutMapping({"/{id}"})
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Update user", description = "Updates an existing user")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User updated",
                content = @Content(schema = @Schema(implementation = BIUserDTO.class))),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<BIUserDTO> update(@Parameter(description = "User ID", required = true) @PathVariable Integer id, @RequestBody BIUserDTO userDTO){
        BIUserDTO responseDto = biUserService.update(id, userDTO);
        if (responseDto != null) {
            return ResponseEntity.ok(responseDto);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

    }

    @PatchMapping({"/{id}"})
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Patch user", description = "Partially updates an existing user")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User patched",
                content = @Content(schema = @Schema(implementation = BIUserDTO.class))),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    public ResponseEntity<BIUserDTO> patch(@Parameter(description = "User ID", required = true) @PathVariable Integer id, @RequestBody BIUserDTO userDTO){
        BIUserDTO responseDto = biUserService.patch(id, userDTO);
        if (responseDto != null) {
            return ResponseEntity.ok(responseDto);
        }
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }

    @PatchMapping({"/{id}/interface/{interfaceId}"})
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Update user interface permission", description = "Sets the permission level (action-weight bitmask) for a user on an interface")
    @ApiResponses({
        @ApiResponse(responseCode = "204", description = "Permission updated"),
        @ApiResponse(responseCode = "403", description = "Access denied")
    })
    public ResponseEntity<Void> updateInterfacePermission(
            @Parameter(description = "User ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Interface ID", required = true) @PathVariable Integer interfaceId,
            @RequestBody com.msoft.mbi.data.api.dtos.PermissionLevelDTO body) {
        permissionService.updateUserInterfacePermission(id, interfaceId, body.permissionLevel());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping({"/{id}"})
    @ResponseStatus(HttpStatus.OK)
    @org.springframework.security.access.prepost.PreAuthorize("hasAuthority('ADMIN')")
    @Operation(summary = "Delete user", description = "Deletes a user by ID")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "User deleted"),
        @ApiResponse(responseCode = "404", description = "User not found")
    })
    public void  delete(@Parameter(description = "User ID", required = true) @PathVariable Integer id) {
        biUserService.deleteById(id);
    }


}
