package com.janne6565.roomie.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class UserEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    /** Null for accounts that only ever signed in through Google or GitHub. */
    private String passwordHash;

    @Column(nullable = false)
    private String displayName;

    /** Bumped to end every session at once; tokens carry the version they were minted with. */
    @Column(nullable = false)
    private int tokenVersion;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant lastSeenAt;
}
