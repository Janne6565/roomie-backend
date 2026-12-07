package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;

/** One person with access, the owner included. */
public record MemberDto(
        @NotNull UUID userId,
        @NotNull String name,
        @NotNull String email,
        @NotNull AccessRole role,
        @NotNull Instant since) {}
