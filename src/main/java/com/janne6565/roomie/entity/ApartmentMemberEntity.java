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

/** Someone other than the owner who joined an apartment through an invite link. */
@Entity
@Table(name = "apartment_members")
@Getter
@Setter
@NoArgsConstructor
public class ApartmentMemberEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID apartmentId;

    @Column(nullable = false)
    private UUID userId;

    /** EDITOR or VIEWER; never OWNER. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AccessRole role;

    @Column(nullable = false)
    private Instant createdAt;
}
