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

/**
 * The server copy of an apartment the owner chose to sync. The id is minted by the client, which
 * created the apartment offline long before the server heard of it. The plan itself (walls,
 * openings, furniture) is an opaque JSON document only the client interprets; the summary fields
 * beside it exist so the list can be drawn without parsing every document.
 */
@Entity
@Table(name = "apartments")
@Getter
@Setter
@NoArgsConstructor
public class ApartmentEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID ownerId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String icon;

    @Column(nullable = false)
    private double roomHeight;

    @Column(nullable = false)
    private double areaSquareMetres;

    @Column(nullable = false)
    private int roomCount;

    @Column(nullable = false, columnDefinition = "text")
    private String document;

    /** Increases by one on every accepted write; the client sends the one it last saw. */
    @Column(nullable = false)
    private long revision;

    @Column(nullable = false)
    private boolean deleted;

    /** When the user last changed it on their device, which may be well before it reached us. */
    @Column(nullable = false)
    private Instant clientUpdatedAt;

    /** Who made the last accepted write; null when that account is gone. */
    private UUID updatedBy;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;
}
