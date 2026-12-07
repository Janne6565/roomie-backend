package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;

public record AccessTokenDto(@NotNull String accessToken) {}
