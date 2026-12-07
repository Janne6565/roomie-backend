package com.janne6565.roomie.model.action;

import com.janne6565.roomie.model.core.AccessRole;
import jakarta.validation.constraints.NotNull;

public record ChangeRoleAction(@NotNull AccessRole role) {}
