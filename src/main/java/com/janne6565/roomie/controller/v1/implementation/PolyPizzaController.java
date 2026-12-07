package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.controller.v1.schema.PolyPizzaApi;
import com.janne6565.roomie.model.core.PolyPizzaSearchDto;
import com.janne6565.roomie.services.polypizza.PolyPizzaService;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PolyPizzaController implements PolyPizzaApi {

    private final PolyPizzaService polyPizzaService;

    @Override
    public ResponseEntity<PolyPizzaSearchDto> search(String q, int page) {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .body(polyPizzaService.search(q, page));
    }
}
