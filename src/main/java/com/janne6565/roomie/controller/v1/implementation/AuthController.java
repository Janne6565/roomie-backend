package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.controller.v1.schema.AuthApi;
import com.janne6565.roomie.model.action.LoginAction;
import com.janne6565.roomie.model.action.RegisterAction;
import com.janne6565.roomie.model.core.AccessTokenDto;
import com.janne6565.roomie.model.core.AuthProviderDto;
import com.janne6565.roomie.services.auth.AuthService;
import com.janne6565.roomie.services.auth.RefreshCookieFactory;
import com.janne6565.roomie.services.auth.oauth.OAuthService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AuthController implements AuthApi {

    private final AuthService authService;
    private final OAuthService oAuthService;
    private final RefreshCookieFactory refreshCookieFactory;
    private final TokenResponses tokenResponses;

    @Override
    public ResponseEntity<AccessTokenDto> register(RegisterAction action) {
        return tokenResponses.of(HttpStatus.CREATED, authService.register(action));
    }

    @Override
    public ResponseEntity<AccessTokenDto> login(LoginAction action) {
        return tokenResponses.of(HttpStatus.OK, authService.login(action));
    }

    @Override
    public ResponseEntity<AccessTokenDto> refresh(String refreshToken) {
        return ResponseEntity.ok(new AccessTokenDto(authService.refresh(refreshToken)));
    }

    @Override
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshCookieFactory.clear().toString())
                .build();
    }

    @Override
    public ResponseEntity<List<AuthProviderDto>> providers() {
        return ResponseEntity.ok(oAuthService.availableProviders());
    }
}
