package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.model.core.AccessTokenDto;
import com.janne6565.roomie.services.auth.IssuedTokens;
import com.janne6565.roomie.services.auth.RefreshCookieFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/** Access token in the body, refresh token in the httpOnly cookie. */
@Component
@RequiredArgsConstructor
class TokenResponses {

    private final RefreshCookieFactory refreshCookieFactory;

    ResponseEntity<AccessTokenDto> of(HttpStatus status, IssuedTokens tokens) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE, refreshCookieFactory.create(tokens.refreshToken()).toString())
                .body(new AccessTokenDto(tokens.accessToken()));
    }
}
