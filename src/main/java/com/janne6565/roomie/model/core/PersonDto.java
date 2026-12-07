package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/** Enough of another account to draw an avatar and a name. */
public record PersonDto(@NotNull UUID id, @NotNull String name) {}
