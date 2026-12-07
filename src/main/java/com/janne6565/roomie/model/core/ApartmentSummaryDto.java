package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One row of the sync listing. Deleted apartments are listed too, so other devices drop them. */
public record ApartmentSummaryDto(
        @NotNull UUID id,
        @NotNull String name,
        @NotNull String icon,
        @NotNull Double roomHeight,
        @NotNull Double areaSquareMetres,
        @NotNull Integer roomCount,
        @NotNull Long revision,
        @NotNull Boolean deleted,
        @NotNull Instant clientUpdatedAt,
        @NotNull Instant updatedAt,
        @NotNull AccessRole role,
        @NotNull PersonDto owner,
        PersonDto updatedBy,
        @NotNull List<PersonDto> people) {}
