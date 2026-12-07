package com.janne6565.roomie.controller.v1.schema;

import com.janne6565.roomie.model.core.UserDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@RequestMapping("/api/v1/account")
@Tag(name = "Account")
public interface AccountApi {

    @GetMapping
    @Operation(operationId = "getAccount", summary = "The signed-in account")
    @ApiResponse(responseCode = "200", description = "Account")
    ResponseEntity<UserDto> me();

    @PostMapping("/sign-out-everywhere")
    @Operation(operationId = "signOutEverywhere", summary = "End every session on every device")
    @ApiResponse(responseCode = "204", description = "All sessions ended")
    ResponseEntity<Void> signOutEverywhere();

    @DeleteMapping
    @Operation(operationId = "deleteAccount", summary = "Delete the account and every synced apartment")
    @ApiResponse(responseCode = "204", description = "Deleted")
    ResponseEntity<Void> delete();
}
