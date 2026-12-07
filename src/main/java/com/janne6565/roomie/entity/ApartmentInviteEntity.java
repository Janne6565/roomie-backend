package com.janne6565.roomie.entity;

import com.janne6565.roomie.model.core.AccessRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * An invite link. An apartment has at most one that is not revoked; older ones are kept revoked so
 * a stale link explains itself.
 */
@Entity
@Table(name = "apartment_invites")
@Getter
@Setter
@NoArgsConstructor
public class ApartmentInviteEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID apartmentId;

    @Column(nullable = false, length = 32)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AccessRole role;

    @Column(nullable = false)
    private UUID createdBy;

    @Column(nullable = false)
    private Instant createdAt;

    /** Null when the owner chose "never". */
    private Instant expiresAt;

    private Instant revokedAt;

    public boolean expiredAt(Instant now) {
        return expiresAt != null && !now.isBefore(expiresAt);
    }
}
