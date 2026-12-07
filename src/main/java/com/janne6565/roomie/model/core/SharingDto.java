package com.janne6565.roomie.model.core;

import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;

/**
 * Who has access to an apartment. {@code invite} is filled for the owner only, and only while a
 * link is live; {@code revokedInvite} says whether the last link can still be restored (undo).
 */
public record SharingDto(
        @NotNull UUID apartmentId,
        @NotNull AccessRole role,
        @NotNull List<MemberDto> members,
        InviteDto invite,
        @NotNull Boolean revokedInviteRestorable,
        @NotNull Integer maxMembers) {}
