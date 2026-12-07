package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.controller.v1.schema.InviteApi;
import com.janne6565.roomie.model.core.AcceptedInviteDto;
import com.janne6565.roomie.model.core.InvitePreviewDto;
import com.janne6565.roomie.security.CurrentUser;
import com.janne6565.roomie.services.core.SharingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class InviteController implements InviteApi {

    private final SharingService sharingService;
    private final CurrentUser currentUser;

    @Override
    public ResponseEntity<InvitePreviewDto> preview(String token) {
        return ResponseEntity.ok(sharingService.preview(token, currentUser.optionalId().orElse(null)));
    }

    @Override
    public ResponseEntity<AcceptedInviteDto> accept(String token) {
        return ResponseEntity.ok(sharingService.accept(token, currentUser.id()));
    }
}
