package com.janne6565.roomie.services.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.janne6565.roomie.configuration.RoomieProperties;
import com.janne6565.roomie.entity.ApartmentEntity;
import com.janne6565.roomie.model.action.SaveApartmentAction;
import com.janne6565.roomie.model.core.ApartmentDto;
import com.janne6565.roomie.model.exception.ApartmentLimitException;
import com.janne6565.roomie.model.exception.ApartmentNotFoundException;
import com.janne6565.roomie.model.exception.DocumentTooLargeException;
import com.janne6565.roomie.model.exception.RevisionConflictException;
import com.janne6565.roomie.repository.ApartmentRepository;
import com.janne6565.roomie.services.metrics.RoomieMetrics;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

@ExtendWith(MockitoExtension.class)
class ApartmentServiceTest {

    private static final UUID OWNER = UUID.randomUUID();
    private static final UUID APARTMENT = UUID.randomUUID();

    @Mock
    private ApartmentRepository repository;

    @Mock
    private RoomieMetrics metrics;

    private ApartmentService service;

    @BeforeEach
    void setUp() {
        RoomieProperties properties = new RoomieProperties("http://f", "http://f",
                new RoomieProperties.Jwt("x".repeat(40), Duration.ofMinutes(1), Duration.ofDays(1)),
                new RoomieProperties.Cookie(false), new RoomieProperties.RateLimit(1, 1),
                new RoomieProperties.Limits(2, 2048),
                new RoomieProperties.Ikea("s", "m", "c", "de", "de", "ua", 1), Map.of());
        service = new ApartmentService(repository, JsonMapper.builder().build(), properties, metrics);
    }

    @Test
    void save_createsAtRevisionOne() {
        when(repository.findById(APARTMENT)).thenReturn(Optional.empty());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ApartmentDto saved = service.save(OWNER, APARTMENT, action(null, Map.of("walls", java.util.List.of())));

        assertThat(saved).satisfies(dto -> {
            assertThat(dto.revision()).isEqualTo(1L);
            assertThat(dto.document()).containsKey("walls");
            assertThat(dto.deleted()).isFalse();
        });
        verify(metrics).syncWrite("created");
    }

    @Test
    void save_refusesAStaleBaseRevision() {
        when(repository.findById(APARTMENT)).thenReturn(Optional.of(existing(OWNER, 3)));

        assertThatThrownBy(() -> service.save(OWNER, APARTMENT, action(2L, Map.of())))
                .isInstanceOf(RevisionConflictException.class)
                .satisfies(ex -> assertThat(((RevisionConflictException) ex).getProperties()).containsEntry("currentRevision", 3L));
    }

    @Test
    void save_acceptsTheCurrentBaseRevision() {
        when(repository.findById(APARTMENT)).thenReturn(Optional.of(existing(OWNER, 3)));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.save(OWNER, APARTMENT, action(3L, Map.of())).revision()).isEqualTo(4L);
    }

    @Test
    void save_hidesSomeoneElsesApartment() {
        when(repository.findById(APARTMENT)).thenReturn(Optional.of(existing(UUID.randomUUID(), 1)));

        assertThatThrownBy(() -> service.save(OWNER, APARTMENT, action(1L, Map.of())))
                .isInstanceOf(ApartmentNotFoundException.class);
    }

    @Test
    void save_enforcesTheApartmentLimitOnCreateOnly() {
        when(repository.findById(APARTMENT)).thenReturn(Optional.empty());
        when(repository.countByOwnerIdAndDeletedFalse(OWNER)).thenReturn(2L);

        assertThatThrownBy(() -> service.save(OWNER, APARTMENT, action(null, Map.of())))
                .isInstanceOf(ApartmentLimitException.class);
    }

    @Test
    void save_refusesAnOversizedDocument() {
        assertThatThrownBy(() -> service.save(OWNER, APARTMENT, action(null, Map.of("blob", "x".repeat(4096)))))
                .isInstanceOf(DocumentTooLargeException.class);
    }

    private static SaveApartmentAction action(Long baseRevision, Map<String, Object> document) {
        return new SaveApartmentAction("Flat", "house", 2.5, 40.0, 2, document, baseRevision, Instant.now());
    }

    private static ApartmentEntity existing(UUID owner, long revision) {
        ApartmentEntity entity = new ApartmentEntity();
        entity.setId(APARTMENT);
        entity.setOwnerId(owner);
        entity.setRevision(revision);
        entity.setDocument("{}");
        entity.setCreatedAt(Instant.now());
        return entity;
    }
}
