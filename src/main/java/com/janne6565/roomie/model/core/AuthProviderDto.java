package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;

/** A social sign-in the server is configured for; the client renders a button per entry. */
public record AuthProviderDto(@NotNull String id, @NotNull String displayName) {}
