package com.janne6565.roomie.controller.v1.schema;

import com.janne6565.roomie.model.core.PolyPizzaSearchDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Open to everyone like IKEA; the API key stays here, model files load from Poly Pizza directly. */
@RequestMapping("/api/v1/polypizza")
@Tag(name = "Poly Pizza catalogue")
public interface PolyPizzaApi {

    @GetMapping("/search")
    @Operation(operationId = "searchPolyPizza", summary = "Search free low-poly furniture models")
    @ApiResponse(responseCode = "200", description = "One page of matching models")
    @ApiResponse(responseCode = "503", description = "Poly Pizza is not set up on this server")
    ResponseEntity<PolyPizzaSearchDto> search(
            @RequestParam @NotBlank @Size(max = 100) String q,
            @RequestParam(defaultValue = "0") @Min(0) @Max(20) int page);
}
