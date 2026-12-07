package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AcceptedInviteDto(@NotNull UUID apartmentId, @NotNull AccessRole role) {}
