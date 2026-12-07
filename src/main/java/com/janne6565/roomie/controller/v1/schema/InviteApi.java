package com.janne6565.roomie.controller.v1.schema;

import com.janne6565.roomie.model.core.AcceptedInviteDto;
import com.janne6565.roomie.model.core.InvitePreviewDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@RequestMapping("/api/v1/invites/{token}")
@Tag(name = "Invites")
public interface InviteApi {

    @GetMapping
    @Operation(operationId = "previewInvite", summary = "What an invite link leads to; no sign-in needed")
    @ApiResponse(responseCode = "200", description = "Preview, with the link's status")
    @ApiResponse(responseCode = "404", description = "No such link")
    ResponseEntity<InvitePreviewDto> preview(@PathVariable String token);

    @PostMapping("/accept")
    @Operation(operationId = "acceptInvite", summary = "Join the apartment the link belongs to")
    @ApiResponse(responseCode = "200", description = "Joined, or already had access")
    @ApiResponse(responseCode = "409", description = "Expired, revoked or full")
    ResponseEntity<AcceptedInviteDto> accept(@PathVariable String token);
}
