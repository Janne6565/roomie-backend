package com.janne6565.roomie.controller.v1.schema;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Browser navigations, not XHR: both answer with redirects. */
@RequestMapping("/api/v1/auth/oauth/{provider}")
@Tag(name = "Social sign-in")
public interface OAuthApi {

    @GetMapping("/authorize")
    @Operation(operationId = "oauthAuthorize", summary = "Start a Google or GitHub sign-in")
    @ApiResponse(responseCode = "302", description = "Redirect to the provider")
    ResponseEntity<Void> authorize(@PathVariable String provider);

    @GetMapping("/callback")
    @Operation(operationId = "oauthCallback", summary = "The provider redirects back here")
    @ApiResponse(responseCode = "302", description = "Redirect into the app, or to /welcome with an error")
    ResponseEntity<Void> callback(
            @PathVariable String provider,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @Parameter(hidden = true) @CookieValue(name = "roomie_oauth_state", required = false) String cookieState);
}
