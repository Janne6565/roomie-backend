package com.janne6565.roomie.model.action;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;

/**
 * A full write of one apartment. {@code baseRevision} is the revision the client last saw: null
 * (or 0) when it believes the server has never seen this apartment.
 */
public record SaveApartmentAction(
        @NotBlank @Size(max = 120) String name,
        @NotBlank @Size(max = 32) String icon,
        @NotNull @DecimalMin("1.5") @DecimalMax("10.0") Double roomHeight,
        @NotNull @DecimalMin("0.0") Double areaSquareMetres,
        @NotNull @Min(0) Integer roomCount,
        @NotNull Map<String, Object> document,
        Long baseRevision,
        @NotNull Instant clientUpdatedAt) {}
