package com.janne6565.roomie.model.action;

import com.janne6565.roomie.model.core.AccessRole;
import jakarta.validation.constraints.NotNull;

/** Role for people who join, and whether the link runs out after the usual week. */
public record InviteSettingsAction(@NotNull AccessRole role, @NotNull Boolean expires) {}
