package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

public record UserDto(
        @NotNull UUID id,
        @NotNull String email,
        @NotNull String displayName,
        @NotNull Boolean hasPassword,
        @NotNull List<String> providers) {}
