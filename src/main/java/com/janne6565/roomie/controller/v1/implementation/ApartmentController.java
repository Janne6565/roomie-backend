package com.janne6565.roomie.controller.v1.implementation;

import com.janne6565.roomie.controller.v1.schema.ApartmentApi;
import com.janne6565.roomie.model.action.SaveApartmentAction;
import com.janne6565.roomie.model.core.ApartmentDto;
import com.janne6565.roomie.model.core.ApartmentSummaryDto;
import com.janne6565.roomie.security.CurrentUser;
import com.janne6565.roomie.services.core.ApartmentService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ApartmentController implements ApartmentApi {

    private final ApartmentService apartmentService;
    private final CurrentUser currentUser;

    @Override
    public ResponseEntity<List<ApartmentSummaryDto>> list() {
        return ResponseEntity.ok(apartmentService.list(currentUser.id()));
    }

    @Override
    public ResponseEntity<ApartmentDto> get(UUID id) {
        return ResponseEntity.ok(apartmentService.get(currentUser.id(), id));
    }

    @Override
    public ResponseEntity<ApartmentDto> save(UUID id, SaveApartmentAction action) {
        return ResponseEntity.ok(apartmentService.save(currentUser.id(), id, action));
    }

    @Override
    public ResponseEntity<Void> delete(UUID id) {
        apartmentService.delete(currentUser.id(), id);
        return ResponseEntity.noContent().build();
    }
}
