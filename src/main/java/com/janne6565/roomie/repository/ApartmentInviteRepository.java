package com.janne6565.roomie.repository;

import com.janne6565.roomie.entity.ApartmentInviteEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApartmentInviteRepository extends JpaRepository<ApartmentInviteEntity, UUID> {

    Optional<ApartmentInviteEntity> findByToken(String token);

    Optional<ApartmentInviteEntity> findFirstByApartmentIdAndRevokedAtIsNull(UUID apartmentId);

    Optional<ApartmentInviteEntity> findFirstByApartmentIdOrderByCreatedAtDesc(UUID apartmentId);
}
