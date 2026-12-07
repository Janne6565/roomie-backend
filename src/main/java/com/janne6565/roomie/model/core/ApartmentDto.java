package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ApartmentDto(
        @NotNull UUID id,
        @NotNull String name,
        @NotNull String icon,
        @NotNull Double roomHeight,
        @NotNull Double areaSquareMetres,
        @NotNull Integer roomCount,
        @NotNull Map<String, Object> document,
        @NotNull Long revision,
        @NotNull Boolean deleted,
        @NotNull Instant clientUpdatedAt,
        @NotNull Instant updatedAt,
        @NotNull AccessRole role,
        @NotNull PersonDto owner,
        PersonDto updatedBy,
        @NotNull List<PersonDto> people) {}
