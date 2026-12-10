package com.msoft.mbi.web.controllers;


import com.msoft.mbi.data.api.requests.SignUpRequest;
import com.msoft.mbi.data.api.requests.SigninRequest;
import com.msoft.mbi.data.api.response.JwtAuthenticationResponse;
import com.msoft.mbi.data.services.AuthenticationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Authentication", description = "Authentication operations (sign in / sign up)")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final AuthenticationService authenticationService;

    @PostMapping("/signup")
    @Operation(summary = "Sign up", description = "Registers a new user (currently disabled - public signup not supported)")
    @ApiResponse(responseCode = "200", description = "Authentication response",
            content = @Content(schema = @Schema(implementation = JwtAuthenticationResponse.class)))
    public ResponseEntity<JwtAuthenticationResponse> signup(@RequestBody SignUpRequest request) {
       return ResponseEntity.ok(authenticationService.signup(request));
    }

    @PostMapping("/signin")
    @Operation(summary = "Sign in", description = "Authenticates a user and returns a JWT token")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Authentication successful",
                content = @Content(schema = @Schema(implementation = JwtAuthenticationResponse.class))),
        @ApiResponse(responseCode = "401", description = "Invalid email or password")
    })
    public ResponseEntity<JwtAuthenticationResponse> signin(@RequestBody SigninRequest request) {
        JwtAuthenticationResponse result = authenticationService.signin(request);
        return ResponseEntity.status(result.getAuthToken() == null ? 401 : 200).body(result);
    }


}
