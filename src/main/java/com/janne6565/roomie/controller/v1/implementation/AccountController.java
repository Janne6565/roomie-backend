package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.controller.v1.schema.AccountApi;
import com.janne6565.roomie.model.core.UserDto;
import com.janne6565.roomie.security.CurrentUser;
import com.janne6565.roomie.services.auth.AccountService;
import com.janne6565.roomie.services.auth.AuthService;
import com.janne6565.roomie.services.auth.RefreshCookieFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AccountController implements AccountApi {

    private final AccountService accountService;
    private final AuthService authService;
    private final RefreshCookieFactory refreshCookieFactory;
    private final CurrentUser currentUser;

    @Override
    public ResponseEntity<UserDto> me() {
        return ResponseEntity.ok(accountService.me(currentUser.id()));
    }

    @Override
    public ResponseEntity<Void> signOutEverywhere() {
        authService.signOutEverywhere(currentUser.id());
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, refreshCookieFactory.clear().toString()).build();
    }

    @Override
    public ResponseEntity<Void> delete() {
        accountService.delete(currentUser.id());
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, refreshCookieFactory.clear().toString()).build();
    }
}
