package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** The apartment's live invite link, shown to its owner only. */
public record InviteDto(@NotNull String token, @NotNull AccessRole role, @NotNull Instant createdAt, Instant expiresAt) {}
