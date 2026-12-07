package com.janne6565.roomie.services.core;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.entity.ApartmentEntity;
import com.janne6565.roomie.model.action.SaveApartmentAction;
import com.janne6565.roomie.model.core.ApartmentDto;
import com.janne6565.roomie.model.core.ApartmentSummaryDto;
import com.janne6565.roomie.model.exception.ApartmentLimitException;
import com.janne6565.roomie.model.exception.ApartmentNotFoundException;
import com.janne6565.roomie.model.exception.DocumentTooLargeException;
import com.janne6565.roomie.model.exception.RevisionConflictException;
import com.janne6565.roomie.repository.ApartmentRepository;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Server side of the sync: whole-document writes guarded by a revision number. A write based on
 * an older revision is refused with the current one, and the client decides what wins.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApartmentService {

    private static final TypeReference<Map<String, Object>> DOCUMENT = new TypeReference<>() {};

    private final ApartmentRepository repository;
    private final ObjectMapper objectMapper;
    private final RoomieProperties properties;
    private final RoomieMetrics metrics;

    @Transactional(readOnly = true)
    public List<ApartmentSummaryDto> list(UUID ownerId) {
        return repository.findByOwnerIdOrderByUpdatedAtDesc(ownerId).stream().map(ApartmentService::summary).toList();
    }

    @Transactional(readOnly = true)
    public ApartmentDto get(UUID ownerId, UUID id) {
        return full(repository.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> new ApartmentNotFoundException(id)));
    }

    @Transactional
    public ApartmentDto save(UUID ownerId, UUID id, SaveApartmentAction action) {
        String document = objectMapper.writeValueAsString(action.document());
        int limit = properties.limits().maxDocumentBytes();
        if (document.getBytes(StandardCharsets.UTF_8).length > limit) {
            throw new DocumentTooLargeException(limit);
        }
        ApartmentEntity entity = repository.findById(id).orElse(null);
        Instant now = Instant.now();
        boolean created = entity == null;
        if (created) {
            if (repository.countByOwnerIdAndDeletedFalse(ownerId) >= properties.limits().maxApartmentsPerUser()) {
                throw new ApartmentLimitException(properties.limits().maxApartmentsPerUser());
            }
            entity = new ApartmentEntity();
            entity.setId(id);
            entity.setOwnerId(ownerId);
            entity.setCreatedAt(now);
            entity.setRevision(0);
        } else if (!entity.getOwnerId().equals(ownerId)) {
            // Client-minted ids are random UUIDs; a clash with someone else's is not a real case
            // and must not reveal that the id exists.
            throw new ApartmentNotFoundException(id);
        } else {
            long base = action.baseRevision() == null ? 0 : action.baseRevision();
            if (base != entity.getRevision()) {
                metrics.syncWrite("conflict");
                throw new RevisionConflictException(entity.getRevision());
            }
        }
        entity.setName(action.name().trim());
        entity.setIcon(action.icon());
        entity.setRoomHeight(action.roomHeight());
        entity.setAreaSquareMetres(action.areaSquareMetres());
        entity.setRoomCount(action.roomCount());
        entity.setDocument(document);
        entity.setDeleted(false);
        entity.setClientUpdatedAt(action.clientUpdatedAt());
        entity.setUpdatedAt(now);
        entity.setRevision(entity.getRevision() + 1);
        repository.save(entity);
        metrics.syncWrite(created ? "created" : "updated");
        log.debug("Saved apartment {} at revision {}", id, entity.getRevision());
        return full(entity);
    }

    /** A tombstone, not a delete, so the user's other devices learn to drop their copy. */
    @Transactional
    public void delete(UUID ownerId, UUID id) {
        ApartmentEntity entity = repository.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> new ApartmentNotFoundException(id));
        entity.setDeleted(true);
        entity.setDocument("{}");
        entity.setUpdatedAt(Instant.now());
        entity.setRevision(entity.getRevision() + 1);
        metrics.syncWrite("deleted");
    }

    private static ApartmentSummaryDto summary(ApartmentEntity e) {
        return new ApartmentSummaryDto(e.getId(), e.getName(), e.getIcon(), e.getRoomHeight(), e.getAreaSquareMetres(),
                e.getRoomCount(), e.getRevision(), e.isDeleted(), e.getClientUpdatedAt(), e.getUpdatedAt());
    }

    private ApartmentDto full(ApartmentEntity e) {
        return new ApartmentDto(e.getId(), e.getName(), e.getIcon(), e.getRoomHeight(), e.getAreaSquareMetres(),
                e.getRoomCount(), objectMapper.readValue(e.getDocument(), DOCUMENT), e.getRevision(), e.isDeleted(),
                e.getClientUpdatedAt(), e.getUpdatedAt());
    }
}
