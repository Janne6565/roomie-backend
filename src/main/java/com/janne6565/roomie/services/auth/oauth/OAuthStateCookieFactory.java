package com.janne6565.roomie.services.auth.oauth;

import com.janne6565.roomie.configuration.RoomieProperties;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Binds the OAuth {@code state} to the browser that started the sign-in. A state that is only
 * remembered server-side would accept a callback started in somebody else's browser (login CSRF).
 */
@Component
@RequiredArgsConstructor
public class OAuthStateCookieFactory {

    public static final String COOKIE_NAME = "roomie_oauth_state";
    private static final String PATH = "/api/v1/auth/oauth";
    private static final Duration TTL = Duration.ofMinutes(10);

    private final RoomieProperties properties;

    public ResponseCookie create(String state) {
        return build(state, TTL);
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
