package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/**
 * What the invite page shows. Readable without signing in; {@code myRole} is set only when the
 * caller is signed in and already has access (OWNER for the owner's own link).
 */
public record InvitePreviewDto(
        @NotNull InviteStatus status,
        @NotNull UUID apartmentId,
        @NotNull String apartmentName,
        @NotNull String apartmentIcon,
        @NotNull Double areaSquareMetres,
        @NotNull Integer roomCount,
        @NotNull AccessRole role,
        @NotNull PersonDto owner,
        @NotNull Instant createdAt,
        Instant expiresAt,
        @NotNull Integer maxMembers,
        AccessRole myRole) {}
