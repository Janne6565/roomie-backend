package com.janne6565.roomie.controller.v1.schema;

import com.janne6565.roomie.model.action.SaveApartmentAction;
import com.janne6565.roomie.model.core.ApartmentDto;
import com.janne6565.roomie.model.core.ApartmentSummaryDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@RequestMapping("/api/v1/apartments")
@Tag(name = "Apartments")
public interface ApartmentApi {

    @GetMapping
    @Operation(operationId = "listApartments", summary = "Every synced apartment, deleted ones included")
    @ApiResponse(responseCode = "200", description = "Summaries, newest first")
    ResponseEntity<List<ApartmentSummaryDto>> list();

    @GetMapping("/{id}")
    @Operation(operationId = "getApartment", summary = "One apartment with its plan")
    @ApiResponse(responseCode = "200", description = "Apartment")
    @ApiResponse(responseCode = "404", description = "Unknown or not yours")
    ResponseEntity<ApartmentDto> get(@PathVariable UUID id);

    @PutMapping("/{id}")
    @Operation(operationId = "saveApartment", summary = "Create or replace an apartment")
    @ApiResponse(responseCode = "200", description = "Saved; carries the new revision")
    @ApiResponse(responseCode = "409", description = "Changed elsewhere since baseRevision")
    ResponseEntity<ApartmentDto> save(@PathVariable UUID id, @Valid @RequestBody SaveApartmentAction action);

    @DeleteMapping("/{id}")
    @Operation(operationId = "deleteApartment", summary = "Delete an apartment on every device")
    @ApiResponse(responseCode = "204", description = "Deleted")
    ResponseEntity<Void> delete(@PathVariable UUID id);
}
