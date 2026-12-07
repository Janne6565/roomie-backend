package com.janne6565.roomie.services.auth;

import com.janne6565.roomie.configuration.RoomieProperties;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * The httpOnly refresh cookie. SameSite=Lax rather than Strict: the SSO callback is a cross-site
 * top-level redirect, and a Strict cookie set there would not be sent on the next request.
 */
@Component
@RequiredArgsConstructor
public class RefreshCookieFactory {

    public static final String COOKIE_NAME = "roomie_refresh";
    private static final String PATH = "/api/v1/auth";

    private final RoomieProperties properties;
    private final JwtService jwtService;

    public ResponseCookie create(String refreshToken) {
        return build(refreshToken, jwtService.refreshTokenTtl());
    }

    public ResponseCookie clear() {
        return build("", Duration.ZERO);
    }

    private ResponseCookie build(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(properties.cookie().secure())
                .sameSite("Lax")
                .path(PATH)
                .maxAge(maxAge)
                .build();
    }
}
