package com.janne6565.roomie.controller.v1.schema;

import com.janne6565.roomie.model.core.IkeaModelDto;
import com.janne6565.roomie.model.core.IkeaProductDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Open to everyone, signed in or not: local-only planners furnish with IKEA too. */
@RequestMapping("/api/v1/ikea")
@Tag(name = "IKEA catalogue")
public interface IkeaApi {

    @GetMapping("/search")
    @Operation(operationId = "searchIkea", summary = "Search IKEA products")
    @ApiResponse(responseCode = "200", description = "Matching products")
    ResponseEntity<List<IkeaProductDto>> search(
            @RequestParam @NotBlank @Size(max = 100) String q,
            @RequestParam(defaultValue = "24") @Min(1) @Max(48) int limit);

    @GetMapping("/products/{itemNo}")
    @Operation(operationId = "getIkeaModel", summary = "Dimensions and model location of one product")
    @ApiResponse(responseCode = "200", description = "Model info")
    @ApiResponse(responseCode = "404", description = "IKEA has no 3D model for it")
    ResponseEntity<IkeaModelDto> model(@PathVariable String itemNo);

    @GetMapping(value = "/products/{itemNo}/model.glb", produces = "model/gltf-binary")
    @Operation(operationId = "getIkeaModelFile", summary = "The product's GLB model")
    @ApiResponse(responseCode = "200", description = "GLB bytes")
    @ApiResponse(responseCode = "404", description = "IKEA has no 3D model for it")
    ResponseEntity<byte[]> modelFile(@PathVariable String itemNo);
}
