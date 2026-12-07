package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.controller.v1.schema.IkeaApi;
import com.janne6565.roomie.model.core.IkeaModelDto;
import com.janne6565.roomie.model.core.IkeaProductDto;
import com.janne6565.roomie.services.ikea.IkeaService;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class IkeaController implements IkeaApi {

    private static final MediaType GLB = MediaType.parseMediaType("model/gltf-binary");

    private final IkeaService ikeaService;

    @Override
    public ResponseEntity<List<IkeaProductDto>> search(String q, int limit) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(ikeaService.search(q, limit));
    }

    @Override
    public ResponseEntity<IkeaModelDto> model(String itemNo) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                .body(ikeaService.modelInfo(itemNo));
    }

    @Override
    public ResponseEntity<byte[]> modelFile(String itemNo) {
        // Models do not change under an item number, and the client caches them offline too.
        return ResponseEntity.ok().contentType(GLB)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(ikeaService.modelFile(itemNo));
    }
}
