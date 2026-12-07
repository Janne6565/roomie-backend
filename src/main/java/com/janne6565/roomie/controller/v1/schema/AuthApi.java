package com.janne6565.roomie.controller.v1.schema;

import com.janne6565.roomie.model.action.LoginAction;
import com.janne6565.roomie.model.action.RegisterAction;
import com.janne6565.roomie.model.core.AccessTokenDto;
import com.janne6565.roomie.model.core.AuthProviderDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@RequestMapping("/api/v1/auth")
@Tag(name = "Auth")
public interface AuthApi {

    @PostMapping("/register")
    @Operation(operationId = "register", summary = "Create an account with email and password")
    @ApiResponse(responseCode = "201", description = "Signed in; refresh cookie set")
    @ApiResponse(responseCode = "409", description = "Email already registered")
    ResponseEntity<AccessTokenDto> register(@Valid @RequestBody RegisterAction action);

    @PostMapping("/login")
    @Operation(operationId = "login", summary = "Sign in with email and password")
    @ApiResponse(responseCode = "200", description = "Signed in; refresh cookie set")
    @ApiResponse(responseCode = "401", description = "Wrong email or password")
    ResponseEntity<AccessTokenDto> login(@Valid @RequestBody LoginAction action);

    @PostMapping("/refresh")
    @Operation(operationId = "refresh", summary = "Mint a new access token from the refresh cookie")
    @ApiResponse(responseCode = "200", description = "New access token")
    @ApiResponse(responseCode = "401", description = "No valid session")
    ResponseEntity<AccessTokenDto> refresh(
            @Parameter(hidden = true) @CookieValue(name = "roomie_refresh", required = false) String refreshToken);

    @PostMapping("/logout")
    @Operation(operationId = "logout", summary = "Clear the refresh cookie")
    @ApiResponse(responseCode = "204", description = "Signed out on this device")
    ResponseEntity<Void> logout();

    @GetMapping("/providers")
    @Operation(operationId = "listAuthProviders", summary = "Social sign-ins this server offers")
    @ApiResponse(responseCode = "200", description = "Configured providers")
    ResponseEntity<List<AuthProviderDto>> providers();
}
