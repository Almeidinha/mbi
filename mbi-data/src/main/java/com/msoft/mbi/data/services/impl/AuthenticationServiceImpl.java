package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.requests.SignUpRequest;
import com.msoft.mbi.data.api.requests.SigninRequest;
import com.msoft.mbi.data.api.response.JwtAuthenticationResponse;
import com.msoft.mbi.data.services.AuthenticationService;
import com.msoft.mbi.data.services.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthenticationServiceImpl implements AuthenticationService {
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    @Override public JwtAuthenticationResponse signup(SignUpRequest request) {
        throw new UnsupportedOperationException("Public signup is not supported");
    }

    @Override public JwtAuthenticationResponse signin(SigninRequest request) {
        try {
            var authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
            SecurityContextHolder.getContext().setAuthentication(authentication);
            UserDetails user = (UserDetails) authentication.getPrincipal();
            return JwtAuthenticationResponse.builder().authToken(jwtService.generateToken(user)).email(user.getUsername()).build();
        } catch (AuthenticationException exception) {
            SecurityContextHolder.clearContext();
            return JwtAuthenticationResponse.builder().error("Invalid email or password.")
                    .httpStatus(HttpStatus.UNAUTHORIZED).errorCode(HttpStatus.UNAUTHORIZED.value()).build();
        }
    }
}
