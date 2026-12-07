package com.janne6565.roomie.services.core;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.entity.ApartmentEntity;
import com.janne6565.roomie.entity.ApartmentMemberEntity;
import com.janne6565.roomie.model.core.AccessRole;
import com.janne6565.roomie.model.core.PersonDto;
import com.janne6565.roomie.model.exception.ApartmentReadOnlyException;
import com.janne6565.roomie.model.exception.OwnerOnlyException;
import com.janne6565.roomie.repository.ApartmentInviteRepository;
import com.janne6565.roomie.repository.ApartmentMemberRepository;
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
import java.util.ArrayList;
import java.util.Comparator;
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
 * an older revision is refused with the current one, and the client decides what wins. The owner
 * and editors may write; viewers only read; only the owner deletes.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ApartmentService {

    private static final TypeReference<Map<String, Object>> DOCUMENT = new TypeReference<>() {};

    private final ApartmentRepository repository;
    private final ApartmentMemberRepository memberRepository;
    private final ApartmentInviteRepository inviteRepository;
    private final ApartmentPeople people;
    private final ObjectMapper objectMapper;
    private final RoomieProperties properties;
    private final RoomieMetrics metrics;

    /** Apartments the user owns and those shared with them, deleted ones included, newest first. */
    @Transactional(readOnly = true)
    public List<ApartmentSummaryDto> list(UUID userId) {
        List<ApartmentEntity> apartments = new ArrayList<>(repository.findByOwnerIdOrderByUpdatedAtDesc(userId));
        List<UUID> shared = memberRepository.findByUserId(userId).stream().map(ApartmentMemberEntity::getApartmentId).toList();
        if (!shared.isEmpty()) {
            apartments.addAll(repository.findByIdIn(shared));
        }
        apartments.sort(Comparator.comparing(ApartmentEntity::getUpdatedAt).reversed());
        ApartmentPeople.Directory directory = people.load(apartments);
        return apartments.stream().map(a -> summary(a, directory, userId)).toList();
    }

    @Transactional(readOnly = true)
    public ApartmentDto get(UUID userId, UUID id) {
        ApartmentEntity entity = repository.findById(id).orElseThrow(() -> new ApartmentNotFoundException(id));
        if (people.roleOf(entity, userId).isEmpty()) {
            throw new ApartmentNotFoundException(id);
        }
        return full(entity, userId);
    }

    @Transactional
    public ApartmentDto save(UUID userId, UUID id, SaveApartmentAction action) {
        String document = objectMapper.writeValueAsString(action.document());
        int limit = properties.limits().maxDocumentBytes();
        if (document.getBytes(StandardCharsets.UTF_8).length > limit) {
            throw new DocumentTooLargeException(limit);
        }
        ApartmentEntity entity = repository.findById(id).orElse(null);
        Instant now = Instant.now();
        boolean created = entity == null;
        if (created) {
            if (repository.countByOwnerIdAndDeletedFalse(userId) >= properties.limits().maxApartmentsPerUser()) {
                throw new ApartmentLimitException(properties.limits().maxApartmentsPerUser());
            }
            entity = new ApartmentEntity();
            entity.setId(id);
            entity.setOwnerId(userId);
            entity.setCreatedAt(now);
            entity.setRevision(0);
        } else {
            // Client-minted ids are random UUIDs; a clash with someone else's is not a real case
            // and must not reveal that the id exists.
            AccessRole role = people.roleOf(entity, userId).orElseThrow(() -> new ApartmentNotFoundException(id));
            if (!role.canEdit()) {
                metrics.syncWrite("read-only");
                throw new ApartmentReadOnlyException(id);
            }
            // Only the owner's devices may bring back an apartment the owner deleted.
            if (entity.isDeleted() && role != AccessRole.OWNER) {
                throw new ApartmentNotFoundException(id);
            }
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
        entity.setUpdatedBy(userId);
        entity.setRevision(entity.getRevision() + 1);
        repository.save(entity);
        metrics.syncWrite(created ? "created" : "updated");
        log.debug("Saved apartment {} at revision {}", id, entity.getRevision());
        return full(entity, userId);
    }

    /** A tombstone, not a delete, so the user's other devices learn to drop their copy. */
    @Transactional
    public void delete(UUID userId, UUID id) {
        ApartmentEntity entity = repository.findById(id).orElseThrow(() -> new ApartmentNotFoundException(id));
        AccessRole role = people.roleOf(entity, userId).orElseThrow(() -> new ApartmentNotFoundException(id));
        if (role != AccessRole.OWNER) {
            throw new OwnerOnlyException("delete an apartment");
        }
        // Members keep their membership, so their devices see the tombstone and say who deleted it.
        inviteRepository.findFirstByApartmentIdAndRevokedAtIsNull(id).ifPresent(invite -> invite.setRevokedAt(Instant.now()));
        entity.setDeleted(true);
        entity.setDocument("{}");
        entity.setUpdatedAt(Instant.now());
        entity.setUpdatedBy(userId);
        entity.setRevision(entity.getRevision() + 1);
        metrics.syncWrite("deleted");
    }

    private static ApartmentSummaryDto summary(ApartmentEntity e, ApartmentPeople.Directory directory, UUID userId) {
        return new ApartmentSummaryDto(e.getId(), e.getName(), e.getIcon(), e.getRoomHeight(), e.getAreaSquareMetres(),
                e.getRoomCount(), e.getRevision(), e.isDeleted(), e.getClientUpdatedAt(), e.getUpdatedAt(),
                directory.roleOf(e, userId), directory.person(e.getOwnerId()), updatedBy(e, directory),
                directory.people(e));
    }

    private ApartmentDto full(ApartmentEntity e, UUID userId) {
        ApartmentPeople.Directory directory = people.load(List.of(e));
        return new ApartmentDto(e.getId(), e.getName(), e.getIcon(), e.getRoomHeight(), e.getAreaSquareMetres(),
                e.getRoomCount(), objectMapper.readValue(e.getDocument(), DOCUMENT), e.getRevision(), e.isDeleted(),
                e.getClientUpdatedAt(), e.getUpdatedAt(), directory.roleOf(e, userId), directory.person(e.getOwnerId()),
                updatedBy(e, directory), directory.people(e));
    }

    private static PersonDto updatedBy(ApartmentEntity e, ApartmentPeople.Directory directory) {
        return e.getUpdatedBy() == null ? null : directory.person(e.getUpdatedBy());
    }
}
