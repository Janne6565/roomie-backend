package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.controller.v1.schema.OAuthApi;
import com.janne6565.roomie.entity.UserEntity;
import com.janne6565.roomie.services.auth.AuthService;
import com.janne6565.roomie.services.auth.RefreshCookieFactory;
import com.janne6565.roomie.services.auth.oauth.OAuthService;
import com.janne6565.roomie.services.auth.oauth.OAuthStateCookieFactory;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * No token ever travels in a URL: the callback sets the refresh cookie and redirects into the
 * app, whose normal cookie bootstrap picks the session up. Failures redirect with an error code.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class OAuthController implements OAuthApi {

    private final OAuthService oAuthService;
    private final AuthService authService;
    private final RefreshCookieFactory refreshCookieFactory;
    private final OAuthStateCookieFactory stateCookieFactory;
    private final RoomieProperties properties;
    private final RoomieMetrics metrics;

    @Override
    public ResponseEntity<Void> authorize(String provider) {
        try {
            String state = oAuthService.newState();
            return ResponseEntity.status(HttpStatus.FOUND)
                    .header(HttpHeaders.SET_COOKIE, stateCookieFactory.create(state).toString())
                    .location(URI.create(oAuthService.authorizationUrl(provider, state)))
                    .build();
        } catch (RuntimeException ex) {
            log.warn("Could not start the {} sign-in: {}", provider, ex.getMessage());
            return redirect(properties.frontendUrl() + "/welcome?oauthError=unavailable");
        }
    }

    @Override
    public ResponseEntity<Void> callback(String provider, String code, String state, String cookieState) {
        UserEntity user;
        try {
            user = oAuthService.handleCallback(provider, code, state, cookieState);
        } catch (RuntimeException ex) {
            log.warn("{} sign-in failed: {}", provider, ex.getMessage());
            metrics.signIn(provider, false);
            return redirect(properties.frontendUrl() + "/welcome?oauthError=failed");
        }
        metrics.signIn(provider, true);
        String refreshToken = authService.issue(user).refreshToken();
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.SET_COOKIE, refreshCookieFactory.create(refreshToken).toString())
                .header(HttpHeaders.SET_COOKIE, stateCookieFactory.clear().toString())
                .location(URI.create(properties.frontendUrl() + "/apartments?signedIn=1"))
                .build();
    }

    private ResponseEntity<Void> redirect(String location) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.SET_COOKIE, stateCookieFactory.clear().toString())
                .location(URI.create(location))
                .build();
    }
}
