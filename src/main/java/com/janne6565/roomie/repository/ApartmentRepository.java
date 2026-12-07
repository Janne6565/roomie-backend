package com.janne6565.roomie.repository;

import com.janne6565.roomie.entity.ApartmentEntity;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApartmentRepository extends JpaRepository<ApartmentEntity, UUID> {

    List<ApartmentEntity> findByOwnerIdOrderByUpdatedAtDesc(UUID ownerId);

    List<ApartmentEntity> findByIdIn(Collection<UUID> ids);

    long countByOwnerIdAndDeletedFalse(UUID ownerId);

    long countByDeletedFalse();
}
