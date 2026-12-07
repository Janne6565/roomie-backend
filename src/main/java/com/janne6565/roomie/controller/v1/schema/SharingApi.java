package com.janne6565.roomie.controller.v1.schema;

import com.janne6565.roomie.model.action.ChangeRoleAction;
import com.janne6565.roomie.model.action.InviteSettingsAction;
import com.janne6565.roomie.model.core.SharingDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@RequestMapping("/api/v1/apartments/{id}")
@Tag(name = "Sharing")
public interface SharingApi {

    @GetMapping("/sharing")
    @Operation(operationId = "getSharing", summary = "People with access and, for the owner, the invite link")
    @ApiResponse(responseCode = "200", description = "Sharing details")
    @ApiResponse(responseCode = "404", description = "Unknown, deleted, or no access")
    ResponseEntity<SharingDto> sharing(@PathVariable UUID id);

    @PostMapping("/invite")
    @Operation(operationId = "createInvite", summary = "Create a new invite link; the old one stops working")
    @ApiResponse(responseCode = "200", description = "Sharing details with the new link")
    @ApiResponse(responseCode = "403", description = "Not the owner")
    ResponseEntity<SharingDto> createInvite(@PathVariable UUID id, @Valid @RequestBody InviteSettingsAction action);

    @PatchMapping("/invite")
    @Operation(operationId = "updateInvite", summary = "Change role or expiry of the live invite link")
    @ApiResponse(responseCode = "200", description = "Sharing details")
    @ApiResponse(responseCode = "404", description = "No live link")
    ResponseEntity<SharingDto> updateInvite(@PathVariable UUID id, @Valid @RequestBody InviteSettingsAction action);

    @DeleteMapping("/invite")
    @Operation(operationId = "revokeInvite", summary = "Turn the invite link off; members keep access")
    @ApiResponse(responseCode = "200", description = "Sharing details")
    ResponseEntity<SharingDto> revokeInvite(@PathVariable UUID id);

    @PostMapping("/invite/restore")
    @Operation(operationId = "restoreInvite", summary = "Undo the last revoke")
    @ApiResponse(responseCode = "200", description = "Sharing details")
    ResponseEntity<SharingDto> restoreInvite(@PathVariable UUID id);

    @PutMapping("/members/{userId}")
    @Operation(operationId = "changeMemberRole", summary = "Make a member an editor or a viewer")
    @ApiResponse(responseCode = "200", description = "Sharing details")
    @ApiResponse(responseCode = "403", description = "Not the owner")
    ResponseEntity<SharingDto> changeRole(
            @PathVariable UUID id, @PathVariable UUID userId, @Valid @RequestBody ChangeRoleAction action);

    @DeleteMapping("/members/{userId}")
    @Operation(operationId = "removeMember", summary = "Remove a member, or leave when it is yourself")
    @ApiResponse(responseCode = "204", description = "Removed")
    @ApiResponse(responseCode = "403", description = "Removing someone else without being the owner")
    @ApiResponse(responseCode = "409", description = "The owner cannot leave")
    ResponseEntity<Void> removeMember(@PathVariable UUID id, @PathVariable UUID userId);
}
