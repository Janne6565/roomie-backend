package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.controller.v1.schema.SharingApi;
import com.janne6565.roomie.model.action.ChangeRoleAction;
import com.janne6565.roomie.model.action.InviteSettingsAction;
import com.janne6565.roomie.model.core.SharingDto;
import com.janne6565.roomie.security.CurrentUser;
import com.janne6565.roomie.services.core.SharingService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class SharingController implements SharingApi {

    private final SharingService sharingService;
    private final CurrentUser currentUser;

    @Override
    public ResponseEntity<SharingDto> sharing(UUID id) {
        return ResponseEntity.ok(sharingService.sharing(currentUser.id(), id));
    }

    @Override
    public ResponseEntity<SharingDto> createInvite(UUID id, InviteSettingsAction action) {
        return ResponseEntity.ok(sharingService.createInvite(currentUser.id(), id, action));
    }

    @Override
    public ResponseEntity<SharingDto> updateInvite(UUID id, InviteSettingsAction action) {
        return ResponseEntity.ok(sharingService.updateInvite(currentUser.id(), id, action));
    }

    @Override
    public ResponseEntity<SharingDto> revokeInvite(UUID id) {
        return ResponseEntity.ok(sharingService.revokeInvite(currentUser.id(), id));
    }

    @Override
    public ResponseEntity<SharingDto> restoreInvite(UUID id) {
        return ResponseEntity.ok(sharingService.restoreInvite(currentUser.id(), id));
    }

    @Override
    public ResponseEntity<SharingDto> changeRole(UUID id, UUID userId, ChangeRoleAction action) {
        return ResponseEntity.ok(sharingService.changeRole(currentUser.id(), id, userId, action.role()));
    }

    @Override
    public ResponseEntity<Void> removeMember(UUID id, UUID userId) {
        sharingService.removeMember(currentUser.id(), id, userId);
        return ResponseEntity.noContent().build();
    }
}
